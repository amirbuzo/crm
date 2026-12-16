package com.infocrm.ai;

import static org.springframework.http.HttpStatus.*;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.infocrm.ai.IdentityPolicy.Identity;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ChatService {
  public record Reply(
      String answer,
      UUID conversationId,
      List<CrmTools.Reference> references,
      List<CrmTools.Evidence> evidence) {}

  private final AiProperties properties;
  private final LanguageModel model;
  private final IdentityPolicy policy;
  private final CrmTools tools;
  private final ConversationStore conversations;
  private final ObjectMapper mapper;
  private final InferenceLimiter limiter;

  public ChatService(
      AiProperties properties,
      LanguageModel model,
      IdentityPolicy policy,
      CrmTools tools,
      ConversationStore conversations,
      ObjectMapper mapper,
      InferenceLimiter limiter) {
    this.properties = properties;
    this.model = model;
    this.policy = policy;
    this.tools = tools;
    this.conversations = conversations;
    this.mapper = mapper;
    this.limiter = limiter;
  }

  public Reply chat(Identity identity, String question, Integer clientId, UUID conversationId) {
    var permissions = policy.snapshot(identity);
    policy.require(permissions, "clients");
    var baseline = permissions.fingerprint();
    if (!model.ready())
      throw new ResponseStatusException(
          SERVICE_UNAVAILABLE, "Configured local Ollama model is unavailable");
    if (!limiter.tryAcquire())
      throw new ResponseStatusException(
          TOO_MANY_REQUESTS, "Inference capacity reached; retry shortly");
    try (var conversation = conversations.acquire(identity, conversationId, clientId);
        var session = model.newSession(LanguageModel.ToolSet.AUTHENTICATED_CRM)) {
      long deadline = System.nanoTime() + properties.timeoutSeconds() * 1_000_000_000L;
      var messages = Harmony.initial();
      var evidence = new ArrayList<CrmTools.Evidence>();
      var references = new LinkedHashSet<CrmTools.Reference>();
      for (String previous : conversation.questions())
        messages.add(
            new Harmony.Message(
                "user",
                null,
                null,
                "Earlier question (retrieve fresh authorized records): " + previous,
                Harmony.END));
      messages.add(
          new Harmony.Message(
              "user",
              null,
              null,
              question
                  + (conversation.clientId == null
                      ? ""
                      : "\nSelected client ID: " + conversation.clientId),
              Harmony.END));
      // Deterministic first read makes every answer grounded even if the model immediately returns
      // final.
      String first = conversation.clientId == null ? "findAccessibleClients" : "getClientActivity";
      var arguments =
          conversation.clientId == null
              ? mapper.createObjectNode().put("query", "")
              : mapper.createObjectNode().put("clientId", conversation.clientId).put("days", 30);
      addResult(identity, conversation.clientId, first, arguments, messages, evidence, references);
      for (int round = 0; round < properties.maxToolRounds(); round++) {
        if (System.nanoTime() > deadline)
          throw new ResponseStatusException(SERVICE_UNAVAILABLE, "Inference time budget exhausted");
        var turn = session.complete(messages, deadline);
        if (turn.answer() != null) {
          if (!baseline.equals(policy.snapshot(identity).fingerprint()))
            throw new ResponseStatusException(
                CONFLICT, "Access changed during the request; retry with current permissions");
          conversation.commit(question);
          return new Reply(
              turn.answer(), conversation.id, List.copyOf(references), List.copyOf(evidence));
        }
        if (turn.call() == null)
          throw new ResponseStatusException(SERVICE_UNAVAILABLE, "Incomplete model response");
        addResult(
            identity,
            conversation.clientId,
            turn.call().name(),
            turn.call().arguments(),
            messages,
            evidence,
            references);
      }
      throw new ResponseStatusException(SERVICE_UNAVAILABLE, "Model tool-call budget exhausted");
    } finally {
      limiter.release();
    }
  }

  private void addResult(
      Identity identity,
      Integer focused,
      String name,
      com.fasterxml.jackson.databind.JsonNode args,
      List<Harmony.Message> messages,
      List<CrmTools.Evidence> evidence,
      Set<CrmTools.Reference> references) {
    CrmTools.Result result = tools.execute(identity, name, args, focused);
    evidence.add(result.evidence());
    references.addAll(result.references());
    messages.add(
        new Harmony.Message(
            "assistant", "commentary", "functions." + name, args.toString(), Harmony.HANDOFF));
    try {
      messages.add(
          new Harmony.Message(
              "functions." + name,
              "commentary",
              "assistant",
              mapper.writeValueAsString(result.evidence().result()),
              Harmony.END));
    } catch (Exception ex) {
      throw new ResponseStatusException(
          SERVICE_UNAVAILABLE, "Could not prepare authorized tool evidence");
    }
  }
}
