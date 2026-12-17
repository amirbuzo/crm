package com.infocrm.ai;

import static org.springframework.http.HttpStatus.*;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.infocrm.ai.IdentityPolicy.Identity;
import java.util.*;
import java.time.*;
import org.springframework.beans.factory.annotation.Value;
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
  private final ZoneId timeZone;

  public ChatService(
      AiProperties properties,
      LanguageModel model,
      IdentityPolicy policy,
      CrmTools tools,
      ConversationStore conversations,
      ObjectMapper mapper,
      InferenceLimiter limiter,
      @Value("${AI_TIME_ZONE:UTC}") String timeZone) {
    this.properties = properties;
    this.model = model;
    this.policy = policy;
    this.tools = tools;
    this.conversations = conversations;
    this.mapper = mapper;
    this.limiter = limiter;
    this.timeZone = ZoneId.of(timeZone);
  }

  public Reply chat(Identity identity, String question, Integer clientId, UUID conversationId) {
    var permissions = policy.snapshot(identity);
    var baseline = permissions.fingerprint();
    if (!model.ready())
      throw new ResponseStatusException(
          SERVICE_UNAVAILABLE, "Configured local Ollama model is unavailable");
    if (!limiter.tryAcquire())
      throw new ResponseStatusException(
          TOO_MANY_REQUESTS, "Inference capacity reached; retry shortly");
    try (var conversation = conversations.acquire(identity, conversationId, clientId);
        var session = model.newSession(
            LanguageModel.ToolSet.AUTHENTICATED_CRM, toolsForQuestion(question, clientId))) {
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
      // Retrieve every entity explicitly requested before asking Qwen to compose the response.
      for (String first : selectTools(question, conversation.clientId)) {
        var arguments = mapper.createObjectNode();
        if (first.equals("getClientActivity"))
          arguments.put("clientId", conversation.clientId).put("days", 30);
        else if (conversation.clientId != null && !first.equals("findMyTasks"))
          arguments.put("clientId", conversation.clientId);
        else if (first.equals("findAccessibleClients")) arguments.put("query", "");
        addQuestionDates(question, arguments);
        addResult(identity, conversation.clientId, first, arguments, messages, evidence, references);
      }
      for (int round = 0; round < properties.maxToolRounds(); round++) {
        if (System.nanoTime() > deadline)
          throw new ResponseStatusException(SERVICE_UNAVAILABLE, "Inference time budget exhausted");
        var turn = session.complete(messages, deadline);
        if (turn.answer() != null) {
          if (!baseline.equals(policy.snapshot(identity).fingerprint()))
            throw new ResponseStatusException(
                CONFLICT, "Access changed during the request; retry with current permissions");
          String answer = turn.answer();
          if (looksLikeAnalysis(answer) || !coversRequestedEntities(question, evidence, answer))
            answer = groundedSummary(evidence);
          conversation.commit(question);
          return new Reply(
              answer, conversation.id, List.copyOf(references), List.copyOf(evidence));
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

  private boolean looksLikeAnalysis(String answer) {
    String start = answer.stripLeading().toLowerCase(Locale.ROOT);
    return start.matches("(?s)^(okay[, ].*|the user asked.*|let me .*|we need to .*|so first[, ].*|wait[, ].*|the tool (called|response).*|i need to .*)");
  }

  /** Fail closed on chain-of-thought style output, using only the latest server-calculated evidence. */
  private String groundedSummary(List<CrmTools.Evidence> evidence) {
    if (evidence.isEmpty()) return "I could not produce a concise answer. Please retry the question.";
    return evidence.stream().map(this::groundedSummary).filter(s -> !s.isBlank()).distinct()
        .reduce((a, b) -> a + "\n" + b).orElse("I could not produce a concise answer. Please retry the question.");
  }

  private String groundedSummary(CrmTools.Evidence evidence) {
    Map<String, Object> data = evidence.result();
    return switch (evidence.tool()) {
      case "findAccessibleContracts" -> {
        String types = formatCounts(data.get("byContractType"), "contractType");
        String rows = formatRows(data.get("contracts"), row -> "#" + row.get("id") + " — "
            + row.get("client") + ", " + row.get("contractType") + ", " + row.get("starts")
            + " to " + row.get("date") + ", " + row.get("value") + " " + row.get("currency"));
        yield data.get("total") + " accessible contracts; " + data.get("activeToday")
            + " active on " + data.get("asOfDate") + ". By type: " + types + ". " + rows;
      }
      case "findAccessibleClients" -> "There are " + data.get("total") + " accessible clients. "
          + "By business type: " + formatCounts(data.get("businessTypeCounts"), "businessType")
          + ". " + formatRows(data.get("clients"), row -> row.get("name") + " (" + row.get("businessType") + ")");
      case "findClientContacts" -> data.get("total") + " accessible contacts. "
          + formatRows(data.get("contacts"), row -> row.get("name") + " " + row.get("surname")
              + " — " + row.get("position") + ", " + row.get("client"));
      case "findAccessibleInteractions" -> data.get("total") + " accessible interactions. "
          + formatRows(data.get("interactions"), row -> "#" + row.get("id") + " — " + row.get("client")
              + ", " + row.get("date") + ", " + row.get("description"));
      case "findAccessibleRequests" -> data.get("total") + " accessible requests. "
          + formatRows(data.get("requests"), row -> "#" + row.get("id") + " — " + row.get("client")
              + ", " + row.get("date") + ", " + row.get("claim") + ", status " + row.get("status"));
      case "findMyTasks" -> data.get("total") + " tasks assigned to you. "
          + formatRows(data.get("tasks"), row -> "#" + row.get("interactionId") + " — " + row.get("client")
              + ", " + row.get("date") + ", " + row.get("task"));
      case "findAccessibleProspects" -> data.get("total") + " accessible prospects. By stage: "
          + formatCounts(data.get("byStatus"), "stage") + ". "
          + formatRows(data.get("prospects"), row -> "#" + row.get("id") + " - " + row.get("name") + ", status " + row.get("status"));
      case "findAccessibleInteractionLogs" -> data.get("totalLogs") + " interaction logs, covering "
          + data.get("distinctClients") + " distinct clients. "
          + formatRows(data.get("logs"), row -> "#" + row.get("id") + " - " + row.get("client")
              + ", " + row.get("date") + ", " + row.get("note"));
      default -> "The CRM returned supporting records, but I could not format a concise answer. Please retry.";
    };
  }

  @SuppressWarnings("unchecked")
  private String formatCounts(Object value, String label) {
    if (!(value instanceof List<?> rows)) return "not available";
    return rows.stream().filter(Map.class::isInstance).map(Map.class::cast)
        .map(row -> row.get(label) + ": " + row.get("count")).reduce((a, b) -> a + ", " + b).orElse("none");
  }

  @SuppressWarnings("unchecked")
  private String formatRows(Object value, java.util.function.Function<Map<String, Object>, String> formatter) {
    if (!(value instanceof List<?> rows) || rows.isEmpty()) return "No matching records were returned.";
    return rows.stream().filter(Map.class::isInstance).map(row -> formatter.apply((Map<String, Object>) row))
        .reduce((a, b) -> a + "; " + b).orElse("No matching records were returned.");
  }

  private List<String> selectTools(String question, Integer clientId) {
    String q = question.toLowerCase(Locale.ROOT);
    List<String> selected = new ArrayList<>();
    if (q.matches("(?s).*\\b(task|tasks|assigned|assignment|follow[- ]?up|todo|to-do)\\b.*")) selected.add("findMyTasks");
    if (q.matches("(?s).*\\b(contract|contracts|agreement|agreements)\\b.*")) selected.add("findAccessibleContracts");
    if (q.matches("(?s).*\\b(contact|contacts|person|people|email|phone)\\b.*")) selected.add("findClientContacts");
    if (q.matches("(?s).*\\b(request|requests|claim|claims)\\b.*")) selected.add("findAccessibleRequests");
    boolean logOnlyQuestion = q.matches("(?s).*\\binteraction logs?\\b.*") && !q.contains("interactions and logs");
    if (!logOnlyQuestion && q.matches("(?s).*\\b(interaction|interactions|meeting|meetings|activity|activities)\\b.*")) selected.add("findAccessibleInteractions");
    if (q.matches("(?s).*\\b(log|logs|note|notes)\\b.*")) selected.add("findAccessibleInteractionLogs");
    boolean prospectQuestion = q.matches("(?s).*\\b(prospect|prospects|potential client|potential clients|lead|leads)\\b.*");
    if (prospectQuestion) selected.add("findAccessibleProspects");
    if (q.matches("(?s).*\\b(client|clients|customer|customers|business type)\\b.*")
        && (!prospectQuestion || q.matches("(?s).*\\band clients\\b.*"))) selected.add("findAccessibleClients");
    if (!selected.isEmpty()) return selected;
    return List.of(clientId != null ? "getClientActivity" : "findAccessibleClients");
  }

  private Set<String> toolsForQuestion(String question, Integer clientId) {
    var tools = new LinkedHashSet<>(selectTools(question, clientId));
    String q = question.toLowerCase(Locale.ROOT);
    if (clientId != null) {
      if (q.matches("(?s).*\\b(interaction|interactions|activity|activities|history|happened)\\b.*"))
        tools.add("getClientActivity");
      if (q.matches("(?s).*\\b(request|requests|claim|claims|open)\\b.*"))
        tools.add("getOpenRequests");
      if (q.matches("(?s).*\\b(contract|contracts|agreement|agreements|status)\\b.*"))
        tools.add("getContractStatus");
    }
    return Collections.unmodifiableSet(tools);
  }

  private void addQuestionDates(String question, ObjectNode args) {
    String q = question.toLowerCase(Locale.ROOT);
    LocalDate today = LocalDate.now(timeZone), from = null, to = null;
    var explicit = java.util.regex.Pattern.compile("from\\s+(\\d{4}-\\d{2}-\\d{2})\\s+to\\s+(\\d{4}-\\d{2}-\\d{2})").matcher(q);
    try {
      if (explicit.find()) {
        from = LocalDate.parse(explicit.group(1));
        to = LocalDate.parse(explicit.group(2));
      } else if (q.contains("last month")) {
        LocalDate month = today.minusMonths(1).withDayOfMonth(1);
        from = month;
        to = month.withDayOfMonth(month.lengthOfMonth());
      } else if (q.contains("this month") || q.contains("month to date") || q.contains("current month")) {
        from = today.withDayOfMonth(1);
        to = today;
      } else {
        var days = java.util.regex.Pattern.compile("last\\s+(\\d{1,4})\\s+days?").matcher(q);
        if (days.find()) {
          int count = Math.min(3650, Integer.parseInt(days.group(1)));
          from = today.minusDays(count - 1L);
          to = today;
        } else if (q.contains("last 30 days")) {
          from = today.minusDays(29);
          to = today;
        }
      }
    } catch (DateTimeException | NumberFormatException ignored) {
      return;
    }
    if (from != null && to != null && !to.isBefore(from)) {
      args.put("fromDate", from.toString());
      args.put("toDate", to.toString());
    }
  }

  private boolean coversRequestedEntities(String question, List<CrmTools.Evidence> evidence, String answer) {
    String q = question.toLowerCase(Locale.ROOT), a = answer.toLowerCase(Locale.ROOT);
    if (a.matches("(?s).*\\bnote:\\s*\\w{1,24}$") || a.stripTrailing().endsWith(":")) return false;
    if (a.contains("across all statuses") || a.contains("you may need to")
        || a.contains("should assign") || a.contains("i recommend")) return false;
    Map<String, String> toolTerms = Map.of("contract", "findAccessibleContracts", "contact", "findClientContacts",
        "request", "findAccessibleRequests", "interaction", "findAccessibleInteractions", "log", "findAccessibleInteractionLogs",
        "task", "findMyTasks", "prospect", "findAccessibleProspects", "client", "findAccessibleClients");
    for (var entry : toolTerms.entrySet()) {
      if (!q.contains(entry.getKey())) continue;
      if (entry.getKey().equals("interaction")
          && q.matches("(?s).*\\binteraction logs?\\b.*") && !q.contains("interactions and logs")) continue;
      if (entry.getKey().equals("client")
          && q.matches("(?s).*\\b(potential clients?|prospects?|leads?)\\b.*")
          && !q.matches("(?s).*\\band clients\\b.*")) continue;
      boolean retrieved = evidence.stream().anyMatch(e -> e.tool().equals(entry.getValue()));
      if (retrieved && !a.contains(entry.getKey())) return false;
    }
    if (q.contains("type") || q.contains("stage")) {
      for (var item : evidence) {
        String groupKey = switch (item.tool()) {
          case "findAccessibleClients" -> "businessTypeCounts";
          case "findAccessibleContracts" -> "byContractType";
          case "findAccessibleProspects" -> "byStatus";
          default -> null;
        };
        if (groupKey == null || !(item.result().get(groupKey) instanceof List<?> groups)) continue;
        String labelKey = groupKey.equals("businessTypeCounts") ? "businessType"
            : groupKey.equals("byContractType") ? "contractType" : "stage";
        for (Object group : groups) {
          if (!(group instanceof Map<?, ?> row)) continue;
          if (!a.contains(String.valueOf(row.get(labelKey)).toLowerCase(Locale.ROOT))
              || !a.contains(String.valueOf(row.get("count")))) return false;
        }
      }
    }
    return true;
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
