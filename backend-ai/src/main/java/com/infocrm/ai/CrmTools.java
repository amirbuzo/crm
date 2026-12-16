package com.infocrm.ai;

import static org.springframework.http.HttpStatus.*;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.infocrm.ai.IdentityPolicy.Identity;
import jakarta.validation.Validator;
import jakarta.validation.constraints.*;
import java.sql.Timestamp;
import java.time.*;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.*;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Component
public class CrmTools {
  public record FindClients(@Size(max = 120) String query) {}

  public record Activity(@Positive int clientId, @Min(1) @Max(365) int days) {}

  public record Client(@Positive int clientId) {}

  public record Reference(String resource, int id, String date) {}

  public record Evidence(String tool, Instant retrievedAt, Map<String, Object> result) {}

  public record Result(Evidence evidence, List<Reference> references) {}

  private final NamedParameterJdbcTemplate jdbc;
  private final IdentityPolicy policy;
  private final ObjectMapper mapper;
  private final Validator validator;

  public CrmTools(
      JdbcTemplate jdbc, IdentityPolicy policy, ObjectMapper mapper, Validator validator) {
    this.jdbc = new NamedParameterJdbcTemplate(jdbc);
    this.policy = policy;
    this.mapper = mapper;
    this.validator = validator;
  }

  final class Scope {
    final MapSqlParameterSource params = new MapSqlParameterSource();
    final String cte;

    Scope(IdentityPolicy.Snapshot snapshot) {
      List<String> tables = new ArrayList<>();
      for (String table :
          List.of(
              "clients",
              "contactclients",
              "contracts",
              "interactionservices",
              "interactionlogs",
              "requests"))
        tables.add(
            table
                + " as(select * from ai_read."
                + table
                + " where "
                + policy.predicate(snapshot, table, params)
                + ")");
      cte = "with " + String.join(",", tables) + " ";
    }

    List<Map<String, Object>> rows(String sql) {
      var rows = jdbc.queryForList(cte + sql, params);
      for (var row : rows)
        row.replaceAll(
            (k, v) ->
                v instanceof Timestamp timestamp ? timestamp.toLocalDateTime().toString() : v);
      return rows;
    }

    long count(String sql) {
      return jdbc.queryForObject(cte + sql, params, Long.class);
    }

    void client(int id) {
      params.addValue("clientId", id);
      if (count("select count(*) from clients where id=:clientId") != 1)
        throw new ResponseStatusException(NOT_FOUND, "Client unavailable");
    }
  }

  static final String INTERACTIONS =
      " from interactionservices i join contactclients cc on cc.id=i.clientcontactid join clients c"
          + " on c.id=cc.clientid where c.id=:clientId";
  static final String REQUESTS =
      " from requests r join contactclients cc on cc.id=r.clientcontactid join clients c on"
          + " c.id=cc.clientid where c.id=:clientId";
  static final String LOGS =
      " from interactionlogs l join interactionservices i on i.id=l.interactionid join"
          + " contactclients cc on cc.id=i.clientcontactid join clients c on c.id=cc.clientid where"
          + " c.id=:clientId";

  @Transactional(
      readOnly = true,
      isolation = org.springframework.transaction.annotation.Isolation.REPEATABLE_READ)
  public Result execute(Identity identity, String name, JsonNode args, Integer focusedClient) {
    var snapshot = policy.snapshot(identity);
    policy.require(snapshot, "clients");
    if (name.equals("findAccessibleClients")) {
      FindClients input = read(args, FindClients.class);
      Scope scope = new Scope(snapshot);
      String q = input.query == null ? "" : input.query;
      scope.params.addValue(
          "query",
          "%"
              + q.toLowerCase(Locale.ROOT)
                  .replace("\\", "\\\\")
                  .replace("%", "\\%")
                  .replace("_", "\\_")
              + "%");
      String where = " where lower(clientname) like :query";
      if (focusedClient != null) {
        scope.client(focusedClient);
        where += " and id=:clientId";
      }
      var rows =
          scope.rows(
              "select id,left(clientname,100) as name from clients"
                  + where
                  + " order by clientname,id limit 5");
      return result(
          name,
          Map.of(
              "total",
              scope.count("select count(*) from clients" + where),
              "clients",
              rows,
              "limit",
              5),
          refs("clients", rows, null));
    }
    int clientId;
    int days = 30;
    if (name.equals("getClientActivity")) {
      var input = read(args, Activity.class);
      clientId = input.clientId;
      days = input.days;
    } else if (Set.of("getOpenRequests", "getContractStatus").contains(name))
      clientId = read(args, Client.class).clientId;
    else throw new ResponseStatusException(SERVICE_UNAVAILABLE, "Unknown model tool");
    if (focusedClient != null && focusedClient != clientId)
      throw new ResponseStatusException(NOT_FOUND, "Client outside selected scope");
    Scope scope = new Scope(snapshot);
    scope.client(clientId);
    var refs = new ArrayList<Reference>();
    refs.add(new Reference("clients", clientId, null));
    if (name.equals("getClientActivity")) {
      LocalDate from = LocalDate.now().minusDays(days - 1), to = LocalDate.now();
      scope
          .params
          .addValue("from", from.atStartOfDay())
          .addValue("to", to.plusDays(1).atStartOfDay());
      String interactions = INTERACTIONS + " and i.datestarted>=:from and i.datestarted<:to",
          logs = LOGS + " and l.createddate>=:from and l.createddate<:to",
          requests = REQUESTS + " and r.createddate>=:from and r.createddate<:to";
      var work =
          scope.rows(
              "select i.id,left(i.userdescription,160) as description,i.datestarted as"
                  + " date,i.status"
                  + interactions
                  + " order by i.datestarted desc,i.id desc limit 3");
      var notes =
          scope.rows(
              "select l.id,i.id as interaction_id,left(l.note,160) as note,l.createddate as"
                  + " date,l.timeperiod as hours"
                  + logs
                  + " order by l.createddate desc,l.id desc limit 3");
      var tickets =
          scope.rows(
              "select r.id,left(r.description,160) as description,r.createddate as date,r.status"
                  + requests
                  + " order by r.createddate desc,r.id desc limit 3");
      refs.addAll(refs("interactionservices", work, "date"));
      refs.addAll(refs("interactionlogs", notes, "date"));
      refs.addAll(refs("requests", tickets, "date"));
      var result = new LinkedHashMap<String, Object>();
      result.put("clientId", clientId);
      result.put("from", from.toString());
      result.put("through", to.toString());
      result.put(
          "counts",
          Map.of(
              "interactions",
              scope.count("select count(*)" + interactions),
              "notes",
              scope.count("select count(*)" + logs),
              "requests",
              scope.count("select count(*)" + requests)));
      result.put("interactions", work);
      result.put("notes", notes);
      result.put("requests", tickets);
      result.put("listLimit", 3);
      result.put(
          "visibility",
          "Only permitted active records; descriptions truncated to 160 characters. Counts cover"
              + " all matching visible records.");
      return result(name, result, refs);
    }
    if (name.equals("getOpenRequests")) {
      policy.require(snapshot, "requests");
      String where = REQUESTS + " and r.status not in(1,2)";
      var rows =
          scope.rows(
              "select r.id,left(r.description,160) as description,r.createddate as date,r.status"
                  + where
                  + " order by r.createddate desc,r.id desc limit 3");
      refs.addAll(refs("requests", rows, "date"));
      return result(
          name,
          Map.of(
              "clientId",
              clientId,
              "openCount",
              scope.count("select count(*)" + where),
              "requests",
              rows,
              "listLimit",
              3),
          refs);
    }
    policy.require(snapshot, "contracts");
    String where = " from contracts ct join clients c on c.id=ct.clientid where c.id=:clientId";
    var rows =
        scope.rows(
            "select ct.id,ct.datestarted as starts,ct.datefinished as"
                + " date,ct.status,ct.contractvalue as value,cu.code as currency from contracts ct"
                + " join clients c on c.id=ct.clientid left join ai_read.currency cu on"
                + " cu.id=ct.currency where c.id=:clientId order by ct.datefinished desc,ct.id desc"
                + " limit 3");
    refs.addAll(refs("contracts", rows, "date"));
    var currencies =
        scope.rows(
            "select cu.code as currency,count(*) as contracts,sum(ct.contractvalue) as value from"
                + " contracts ct join clients c on c.id=ct.clientid left join ai_read.currency cu"
                + " on cu.id=ct.currency where c.id=:clientId and ct.status=0 and"
                + " ct.datestarted<=current_timestamp and ct.datefinished>=current_timestamp group"
                + " by cu.code order by cu.code");
    return result(
        name,
        Map.of(
            "clientId",
            clientId,
            "total",
            scope.count("select count(*)" + where),
            "liveCount",
            scope.count(
                "select count(*)"
                    + where
                    + " and ct.status=0 and ct.datestarted<=current_timestamp and"
                    + " ct.datefinished>=current_timestamp"),
            "liveValueByCurrency",
            currencies,
            "contracts",
            rows,
            "listLimit",
            3),
        refs);
  }

  private <T> T read(JsonNode args, Class<T> type) {
    try {
      T input = mapper.treeToValue(args, type);
      if (input == null || !validator.validate(input).isEmpty())
        throw new IllegalArgumentException();
      return input;
    } catch (Exception ex) {
      throw new ResponseStatusException(SERVICE_UNAVAILABLE, "Invalid typed model tool arguments");
    }
  }

  private Result result(String name, Map<String, Object> result, List<Reference> refs) {
    return new Result(new Evidence(name, Instant.now(), result), List.copyOf(refs));
  }

  private List<Reference> refs(String resource, List<Map<String, Object>> rows, String date) {
    return rows.stream()
        .map(
            row ->
                new Reference(
                    resource,
                    ((Number) row.get("id")).intValue(),
                    date == null || row.get(date) == null ? null : String.valueOf(row.get(date))))
        .toList();
  }
}
