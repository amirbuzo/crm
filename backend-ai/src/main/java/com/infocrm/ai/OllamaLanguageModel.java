package com.infocrm.ai;

import static org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Set;
import org.springframework.web.server.ResponseStatusException;

/** Ollama-backed model client. All CRM access stays in the existing typed Java tools. */
public final class OllamaLanguageModel implements LanguageModel {
  private final AiProperties properties;
  private final ObjectMapper mapper;
  private final HttpClient http =
      HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build();
  private final URI baseUri;

  public OllamaLanguageModel(AiProperties properties, ObjectMapper mapper) {
    this.properties = properties;
    this.mapper = mapper;
    this.baseUri = URI.create(properties.ollamaBaseUrl().replaceAll("/+$", ""));
  }

  @Override
  public boolean ready() {
    try {
      HttpRequest request =
          HttpRequest.newBuilder(baseUri.resolve("/api/tags"))
              .timeout(Duration.ofSeconds(3))
              .GET()
              .build();
      HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
      if (response.statusCode() != 200) return false;
      JsonNode models = mapper.readTree(response.body()).path("models");
      for (JsonNode model : models) {
        if (properties.modelTag().equals(model.path("name").asText())
            || properties.modelTag().equals(model.path("model").asText())) return true;
      }
      return false;
    } catch (Exception ex) {
      return false;
    }
  }

  @Override
  public Session newSession() {
    return newSession(ToolSet.AUTHENTICATED_CRM);
  }

  @Override
  public Session newSession(ToolSet toolSet) {
    return newSession(toolSet, Set.of());
  }

  @Override
  public Session newSession(ToolSet toolSet, Set<String> allowedTools) {
    return (messages, deadlineNanos) -> complete(messages, deadlineNanos, toolSet, allowedTools);
  }

  private Harmony.Turn complete(List<Harmony.Message> messages, long deadlineNanos, ToolSet toolSet,
      Set<String> allowedTools) {
    try {
      ObjectNode request = mapper.createObjectNode();
      request.put("model", properties.modelTag());
      request.put("stream", false);
      request.put("think", false);
      request.put("keep_alive", "5m");
      ObjectNode options = request.putObject("options");
      options.put("num_ctx", properties.contextTokens());
      options.put("num_predict", toolSet == ToolSet.UNAUTHENTICATED_AGENT ? Math.min(properties.outputTokens(), 96) : properties.outputTokens());
      if (toolSet == ToolSet.UNAUTHENTICATED_AGENT) options.put("temperature", 0.1);
      ArrayNode history = request.putArray("messages");
      for (Harmony.Message message : messages) history.add(toOllamaMessage(message));
      if (toolSet == ToolSet.UNAUTHENTICATED_AGENT) request.set("format", agentIntentFormat());
      else request.set("tools", tools(toolSet, allowedTools));

      long remaining = deadlineNanos - System.nanoTime();
      if (remaining <= 0) throw unavailable("Inference time budget exhausted");
      HttpRequest httpRequest =
          HttpRequest.newBuilder(baseUri.resolve("/api/chat"))
              .timeout(Duration.ofNanos(remaining))
              .header("Content-Type", "application/json")
              .POST(HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(request)))
              .build();
      HttpResponse<String> response = http.send(httpRequest, HttpResponse.BodyHandlers.ofString());
      if (response.statusCode() != 200) throw unavailable("Local model request failed");
      JsonNode message = mapper.readTree(response.body()).path("message");
      if (toolSet == ToolSet.UNAUTHENTICATED_AGENT) return parseAgentIntent(message);
      if (!message.path("tool_calls").isMissingNode() && message.path("tool_calls").size() > 0) {
        if (message.path("tool_calls").size() != 1)
          throw unavailable("Model returned multiple tool calls in one turn");
        JsonNode call = message.path("tool_calls").get(0).path("function");
        String name = call.path("name").asText();
        JsonNode arguments = call.path("arguments");
        if (arguments.isTextual()) arguments = mapper.readTree(arguments.asText());
        if (!name.matches("[A-Za-z]+") || !arguments.isObject())
          throw unavailable("Model returned an invalid typed tool call");
        return new Harmony.Turn(null, new Harmony.ToolCall(name, arguments));
      }
      String answer = userFacingText(message);
      if (answer.isBlank()) throw unavailable("Model returned an empty response");
      return new Harmony.Turn(answer, null);
    } catch (ResponseStatusException ex) {
      throw ex;
    } catch (InterruptedException ex) {
      Thread.currentThread().interrupt();
      throw unavailable("Local model request was interrupted");
    } catch (Exception ex) {
      throw unavailable("Local model request failed or exceeded its time budget");
    }
  }

  private Harmony.Turn parseAgentIntent(JsonNode message) throws Exception {
    JsonNode intent=mapper.readTree(message.path("content").asText(""));
    String action=intent.path("action").asText();
    if(action.equals("tool")) {
      String name=intent.path("tool").asText(); JsonNode args=intent.path("arguments");
      if(!Set.of("countPotentialClients","countInteractionLogs","countActiveContracts","findClientByNipt","searchClientsByLocation","findClientsWithActiveContractsAndNoRecentInteractions","queryCrm").contains(name)||!args.isObject())throw unavailable("Model returned an invalid CRM intent");
      return new Harmony.Turn(null,new Harmony.ToolCall(name,args));
    }
    if(action.equals("clarify")) {
      String question=intent.path("clarification").asText("").strip();
      if(question.isBlank())throw unavailable("Model returned an empty clarification");
      return new Harmony.Turn(question,null);
    }
    throw unavailable("Model returned an invalid agent action");
  }

  private ObjectNode agentIntentFormat() {
    ObjectNode schema=mapper.createObjectNode();
    schema.put("type","object");
    ObjectNode props=schema.putObject("properties");
    props.putObject("action").put("type","string").putArray("enum").add("tool").add("clarify");
    props.putObject("tool").put("type","string").putArray("enum").add("countPotentialClients").add("countInteractionLogs").add("countActiveContracts").add("findClientByNipt").add("searchClientsByLocation").add("findClientsWithActiveContractsAndNoRecentInteractions").add("queryCrm").add("");
    ObjectNode args=props.putObject("arguments");args.put("type","object");args.put("additionalProperties",true);
    props.putObject("clarification").put("type","string").put("maxLength",180);
    schema.putArray("required").add("action").add("tool").add("arguments").add("clarification");
    schema.put("additionalProperties",false);
    return schema;
  }

  /** Qwen may place private analysis before an explicit closing think marker despite think=false. */
  static String userFacingText(JsonNode message) {
    String answer = message.path("content").asText("");
    int closingThink = answer.lastIndexOf("</think>");
    if (closingThink >= 0) answer = answer.substring(closingThink + "</think>".length());
    else {
      int openingThink = answer.indexOf("<think>");
      if (openingThink >= 0) {
        int closing = answer.indexOf("</think>", openingThink + "<think>".length());
        if (closing < 0) return "";
        answer = answer.substring(closing + "</think>".length());
      }
    }
    return answer.strip();
  }

  private ObjectNode toOllamaMessage(Harmony.Message source) throws Exception {
    ObjectNode message = mapper.createObjectNode();
    if (source.role().equals("assistant") && source.recipient() != null) {
      message.put("role", "assistant");
      message.put("content", "");
      ArrayNode calls = message.putArray("tool_calls");
      ObjectNode call = calls.addObject().put("type", "function");
      ObjectNode function = call.putObject("function");
      function.put("name", source.recipient().substring("functions.".length()));
      function.set("arguments", mapper.readTree(source.body()));
    } else if (source.role().startsWith("functions.")) {
      message.put("role", "tool");
      message.put("tool_name", source.role().substring("functions.".length()));
      message.put("content", source.body());
    } else {
      message.put("role", source.role().equals("developer") ? "system" : source.role());
      message.put("content", source.body());
    }
    return message;
  }

  private ArrayNode tools(ToolSet toolSet, Set<String> allowedTools) throws Exception {
    if (toolSet == ToolSet.UNAUTHENTICATED_AGENT) return agentTools();
    ArrayNode all = (ArrayNode)
        mapper.readTree(
            """
            [
              {"type":"function","function":{"name":"findAccessibleClients","description":"Search permitted clients; returns exact total and group counts by CRM business type plus up to 25 records. Use for client type and client count questions.","parameters":{"type":"object","properties":{"query":{"type":"string"}}}}},
              {"type":"function","function":{"name":"findAccessibleProspects","description":"Count distinct active potential-client records (prospects), group counts by the verified CRM stages 0 Unknown, 1 Early stage, 2 Mature, and list a page. This is separate from registered clients.","parameters":{"type":"object","properties":{"query":{"type":"string"},"status":{"type":"integer","enum":[0,1,2]},"fromDate":{"type":"string","format":"date"},"toDate":{"type":"string","format":"date"},"page":{"type":"integer","minimum":0},"size":{"type":"integer","minimum":1,"maximum":25}}}}},
              {"type":"function","function":{"name":"findAccessibleContracts","description":"List and count permitted contracts across accessible clients, grouped by contract type; includes live-today count, dates, status, value, and currency. Optional clientId, date range, status, page, size.","parameters":{"type":"object","properties":{"clientId":{"type":"integer"},"fromDate":{"type":"string","format":"date"},"toDate":{"type":"string","format":"date"},"status":{"type":"integer"},"page":{"type":"integer","minimum":0},"size":{"type":"integer","minimum":1,"maximum":25}}}}},
              {"type":"function","function":{"name":"findClientContacts","description":"Search permitted contacts by name, role, client, and email/phone; returns exact count and a page. Optional clientId and query.","parameters":{"type":"object","properties":{"clientId":{"type":"integer"},"query":{"type":"string"},"page":{"type":"integer","minimum":0},"size":{"type":"integer","minimum":1,"maximum":25}}}}},
              {"type":"function","function":{"name":"findAccessibleInteractions","description":"Count and list permitted interaction services, optionally filtered by client, text, status, and inclusive local date range. Interactions are distinct from interaction logs.","parameters":{"type":"object","properties":{"clientId":{"type":"integer"},"query":{"type":"string"},"status":{"type":"integer"},"fromDate":{"type":"string","format":"date"},"toDate":{"type":"string","format":"date"},"page":{"type":"integer","minimum":0},"size":{"type":"integer","minimum":1,"maximum":25}}}}},
              {"type":"function","function":{"name":"findAccessibleInteractionLogs","description":"Count distinct authorized interaction log records by interactionlogs.createddate, separately from the parent interaction. Returns the distinct-client count, a paginated list, and optional client/channel/date filters.","parameters":{"type":"object","properties":{"clientId":{"type":"integer"},"channel":{"type":"integer","enum":[0,1,2]},"fromDate":{"type":"string","format":"date"},"toDate":{"type":"string","format":"date"},"page":{"type":"integer","minimum":0},"size":{"type":"integer","minimum":1,"maximum":25}}}}},
              {"type":"function","function":{"name":"findAccessibleRequests","description":"Count and list permitted CRM requests with client, contact, claim, priority, status, and owner. Optional client, text, status, dates, and page.","parameters":{"type":"object","properties":{"clientId":{"type":"integer"},"query":{"type":"string"},"status":{"type":"integer"},"fromDate":{"type":"string","format":"date"},"toDate":{"type":"string","format":"date"},"page":{"type":"integer","minimum":0},"size":{"type":"integer","minimum":1,"maximum":25}}}}},
              {"type":"function","function":{"name":"findMyTasks","description":"List interactions assigned to the authenticated user only. Do not accept or infer another owner.","parameters":{"type":"object","properties":{}}}},
              {"type":"function","function":{"name":"getClientActivity","description":"Get authorized dated interactions, notes, and requests for one client over a date window.","parameters":{"type":"object","required":["clientId","days"],"properties":{"clientId":{"type":"integer"},"days":{"type":"integer","minimum":1,"maximum":365}}}}},
              {"type":"function","function":{"name":"getOpenRequests","description":"Count and list open requests for one authorized client.","parameters":{"type":"object","required":["clientId"],"properties":{"clientId":{"type":"integer"}}}}},
              {"type":"function","function":{"name":"getContractStatus","description":"Count contracts and group live contract values by currency for one authorized client.","parameters":{"type":"object","required":["clientId"],"properties":{"clientId":{"type":"integer"}}}}}
            ]
            """);
    if (allowedTools == null || allowedTools.isEmpty()) return all;
    ArrayNode selected = mapper.createArrayNode();
    for (JsonNode tool : all) {
      if (allowedTools.contains(tool.path("function").path("name").asText())) selected.add(tool);
    }
    if (selected.isEmpty()) throw unavailable("No CRM tools are available for this question");
    return selected;
  }

  private ArrayNode agentTools() throws Exception {
    return (ArrayNode)
        mapper.readTree(
            """
            [
              {"type":"function","function":{"name":"countPotentialClients","description":"Count distinct active prospect records. Status codes 0 unknown, 1 early stage and 2 mature. Optionally filter inclusive createddate range and a status.","parameters":{"type":"object","properties":{"fromDate":{"type":"string","format":"date"},"toDate":{"type":"string","format":"date"},"status":{"type":"integer","enum":[0,1,2]}}}}},
              {"type":"function","function":{"name":"countInteractionLogs","description":"Count active interaction log records by log createddate, or distinct active clients with logs. Optional date range, clientId, and channel code 0 online, 1 office, 2 outside office.","parameters":{"type":"object","properties":{"fromDate":{"type":"string","format":"date"},"toDate":{"type":"string","format":"date"},"clientId":{"type":"integer"},"channel":{"type":"integer","enum":[0,1,2]},"metric":{"type":"string","enum":["logs","clients"]}}}}},
              {"type":"function","function":{"name":"countActiveContracts","description":"Count active contracts and distinct client holders as of a local date. Active status is 0 and date interval boundaries are inclusive. Optional clientId.","parameters":{"type":"object","properties":{"asOfDate":{"type":"string","format":"date"},"clientId":{"type":"integer"}}}}},
              {"type":"function","function":{"name":"findClientByNipt","description":"Exact parameterized lookup by the CRM NIPT tax identifier. NIPT is not national ID. Return only client IDs and names; report all duplicate matches.","parameters":{"type":"object","required":["nipt"],"properties":{"nipt":{"type":"string","maxLength":50}}}}},
              {"type":"function","function":{"name":"searchClientsByLocation","description":"Search active clients in CRM city, state, or address fields. Return exact total and a page of distinct clients.","parameters":{"type":"object","required":["location"],"properties":{"location":{"type":"string","maxLength":120},"page":{"type":"integer","minimum":0},"size":{"type":"integer","minimum":1,"maximum":25}}}}},
              {"type":"function","function":{"name":"findClientsWithActiveContractsAndNoRecentInteractions","description":"Find active clients in an optional location with an active contract and no active interaction service in the recent day window.","parameters":{"type":"object","properties":{"location":{"type":"string","maxLength":120},"days":{"type":"integer","minimum":1,"maximum":365},"asOfDate":{"type":"string","format":"date"},"page":{"type":"integer","minimum":0,"maximum":1000},"size":{"type":"integer","minimum":1,"maximum":25}}}}},
              {"type":"function","function":{"name":"queryCrm","description":"Structured ad hoc read from approved CRM datasets and catalog fields. Only bound filter values are accepted; raw SQL is forbidden.","parameters":{"type":"object","required":["dataset"],"properties":{"dataset":{"type":"string","enum":["clients","prospects","contracts","interactionLogs","interactions"]},"fields":{"type":"array","items":{"type":"string"},"maxItems":8},"filters":{"type":"array","maxItems":6,"items":{"type":"object","required":["field","operator","value"],"properties":{"field":{"type":"string"},"operator":{"type":"string","enum":["eq","contains","gt","gte","lt","lte"]},"value":{"type":"string","maxLength":250}}}},"aggregate":{"type":"string","enum":["","count","countDistinctClients","sum"]},"aggregateField":{"type":"string"},"groupBy":{"type":"array","items":{"type":"string"},"maxItems":2},"page":{"type":"integer","minimum":0,"maximum":1000},"size":{"type":"integer","minimum":1,"maximum":25}}}}}
            ]
            """);
  }

  private static ResponseStatusException unavailable(String message) {
    return new ResponseStatusException(SERVICE_UNAVAILABLE, message);
  }
}
