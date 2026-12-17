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
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Component
public class CrmTools {
  public record FindClients(@Size(max = 120) String query) {}

  public record Activity(@Positive int clientId, @Min(1) @Max(365) int days) {}

  public record Client(@Positive int clientId) {}

  public record RecordList(@Positive Integer clientId, @Size(max = 120) String query,
      @Min(0) @Max(1000) Integer page, @Min(1) @Max(25) Integer size,
      Integer status, LocalDate fromDate, LocalDate toDate) {}

  public record LogList(@Positive Integer clientId, @Min(0) @Max(2) Integer channel,
      @Min(0) @Max(1000) Integer page, @Min(1) @Max(25) Integer size,
      LocalDate fromDate, LocalDate toDate) {}

  public record ProspectList(@Size(max = 120) String query, Integer status,
      @Min(0) @Max(1000) Integer page, @Min(1) @Max(25) Integer size,
      LocalDate fromDate, LocalDate toDate) {}

  public record Reference(String resource, int id, String date) {}

  public record Evidence(String tool, Instant retrievedAt, Map<String, Object> result) {}

  public record Result(Evidence evidence, List<Reference> references) {}

  private final NamedParameterJdbcTemplate jdbc;
  private final IdentityPolicy policy;
  private final ObjectMapper mapper;
  private final Validator validator;
  private final ZoneId timeZone;

  public CrmTools(
      JdbcTemplate jdbc, IdentityPolicy policy, ObjectMapper mapper, Validator validator,
      @Value("${AI_TIME_ZONE:UTC}") String timeZone) {
    this.jdbc = new NamedParameterJdbcTemplate(jdbc);
    this.policy = policy;
    this.mapper = mapper;
    this.validator = validator;
    this.timeZone = ZoneId.of(timeZone);
  }

  final class Scope {
    final MapSqlParameterSource params = new MapSqlParameterSource();
    final String cte;

    Scope(IdentityPolicy.Snapshot snapshot) {
      List<String> tables = new ArrayList<>();
      for (String table : List.of("clients", "potentialclients", "contactclients", "contracts", "interactionservices",
          "interactionlogs", "requests"))
        tables.add(table + " as(select * from ai_read." + table + " where "
            + policy.predicate(snapshot, table, params) + ")");
      for (String table : List.of("bussinesstypes", "contracttypes", "priorities", "aims",
          "interactioncategories", "claims", "cities", "states", "users"))
        tables.add(table + " as(select * from ai_read." + table + " where isactive=true)");
      tables.add("currency as(select * from ai_read.currency)");
      tables.add("assigns as(select * from ai_read.assigns where isactive=true)");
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
    if (name.equals("findAccessibleClients")) {
      policy.require(snapshot, "clients");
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
      String where = " where lower(c.clientname) like :query";
      if (focusedClient != null) {
        scope.client(focusedClient);
        where += " and c.id=:clientId";
      }
      var rows = scope.rows("select c.id,left(c.clientname,100) as name,c.legalstatus,"
          + "bt.bussinesstype as businessType,p.priorityname as priority,c.clientsincedate "
          + "from clients c left join bussinesstypes bt on bt.id=c.bussinesstype "
          + "left join priorities p on p.id=c.priority" + where + " order by c.clientname,c.id limit 25");
      var byType = scope.rows("select coalesce(bt.bussinesstype,'Unspecified') as businessType,count(distinct c.id) as count "
          + "from clients c left join bussinesstypes bt on bt.id=c.bussinesstype" + where
          + " group by bt.bussinesstype order by count desc,businessType");
      return result(
          name,
          Map.of(
              "total",
              scope.count("select count(*) from clients c" + where),
              "clients",
              rows,
              "businessTypeCounts", byType,
              "limit",
              25),
          refs("clients", rows, null));
    }
    if (name.equals("findAccessibleProspects")) return prospects(snapshot, args);
    if (name.equals("findAccessibleInteractionLogs")) return logs(snapshot, args, focusedClient);
    if (name.equals("findAccessibleContracts")) return contracts(identity, snapshot, args, focusedClient);
    if (name.equals("findClientContacts")) return contacts(identity, snapshot, args, focusedClient);
    if (name.equals("findAccessibleInteractions")) return interactions(identity, snapshot, args, focusedClient);
    if (name.equals("findAccessibleRequests")) return requests(identity, snapshot, args, focusedClient);
    if (name.equals("findMyTasks")) return tasks(identity, snapshot, args);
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
    policy.require(snapshot, "clients");
    Scope scope = new Scope(snapshot);
    scope.client(clientId);
    var refs = new ArrayList<Reference>();
    refs.add(new Reference("clients", clientId, null));
    if (name.equals("getClientActivity")) {
      LocalDate from = LocalDate.now(timeZone).minusDays(days - 1), to = LocalDate.now(timeZone);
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

  private Result prospects(IdentityPolicy.Snapshot snapshot, JsonNode args) {
    policy.require(snapshot, "potentialclients");
    ProspectList input = read(args, ProspectList.class);
    if (input.status != null && (input.status < 0 || input.status > 2))
      throw new ResponseStatusException(BAD_REQUEST, "Unknown prospect status");
    if (input.fromDate != null && input.toDate != null && input.toDate.isBefore(input.fromDate))
      throw new ResponseStatusException(BAD_REQUEST, "End date precedes start date");
    Scope scope = new Scope(snapshot);
    scope.params.addValue("query", pattern(input.query));
    String where = " where p.isactive=true and lower(coalesce(p.name,'')) like :query"
        + (input.status == null ? "" : " and p.status=:status")
        + dateWhere("p.createddate", input.fromDate, input.toDate);
    if (input.status != null) scope.params.addValue("status", input.status);
    bindDateRange(scope, "p.createddate", input.fromDate, input.toDate);
    int page = input.page == null ? 0 : input.page, size = input.size == null ? 5 : input.size;
    long total = scope.count("select count(distinct p.id) from potentialclients p" + where);
    var byStatus = scope.rows("select p.status,case p.status when 0 then 'Unknown' when 1 then 'Early stage' when 2 then 'Mature' else 'Unmapped' end as stage,count(distinct p.id) as count from potentialclients p"
        + where + " group by p.status order by p.status");
    scope.params.addValue("limit", size).addValue("offset", (long) page * size);
    var rows = scope.rows("select p.id,left(p.name,120) as name,p.status,p.createddate as date,p.address,p.priority from potentialclients p"
        + where + " order by p.createddate desc,p.id desc limit :limit offset :offset");
    return result("findAccessibleProspects", Map.of("total", total, "distinctProspectRecords", true,
        "definition", "Distinct active potentialclients records; all CRM stages count as prospects.",
        "byStatus", byStatus, "prospects", rows, "page", page, "size", size,
        "fromDate", value(input.fromDate), "toDate", value(input.toDate),
        "truncated", (long) page * size + rows.size() < total), refs("potentialclients", rows, "date"));
  }

  private Result logs(IdentityPolicy.Snapshot snapshot, JsonNode args, Integer focusedClient) {
    LogList input = read(args, LogList.class);
    RecordList scoped = recordList(snapshot, args, focusedClient, "interactionlogs");
    policy.require(snapshot, "interactionservices");
    if (input.fromDate != null && input.toDate != null && input.toDate.isBefore(input.fromDate))
      throw new ResponseStatusException(BAD_REQUEST, "End date precedes start date");
    Integer clientId = scoped.clientId;
    Scope scope = new Scope(snapshot);
    bindClient(scope, clientId);
    bindDateRange(scope, "l.createddate", input.fromDate, input.toDate);
    if (input.channel != null) scope.params.addValue("channel", input.channel);
    String from = " from interactionlogs l join interactionservices i on i.id=l.interactionid"
        + " join contactclients cc on cc.id=i.clientcontactid join clients c on c.id=cc.clientid";
    String where = " where l.isactive=true and i.isactive=true and cc.isactive=true and c.isactive=true"
        + (clientId == null ? "" : " and c.id=:clientId")
        + (input.channel == null ? "" : " and i.place=:channel")
        + dateWhere("l.createddate", input.fromDate, input.toDate);
    long total = scope.count("select count(distinct l.id)" + from + where);
    long clients = scope.count("select count(distinct c.id)" + from + where);
    int page = input.page == null ? 0 : input.page, size = input.size == null ? 5 : input.size;
    scope.params.addValue("limit", size).addValue("offset", (long) page * size);
    var rows = scope.rows("select l.id,c.id as clientId,c.clientname as client,i.id as interactionId,left(l.note,160) as note,"
        + "l.createddate as date,l.timeperiod as hours,l.interactionstatus as status,l.interactiontype as type,i.place as channel"
        + from + where + " order by l.createddate desc,l.id desc limit :limit offset :offset");
    var refs = new ArrayList<>(refs("interactionlogs", rows, "date"));
    for (var row : rows) {
      refs.add(new Reference("clients", ((Number) row.get("clientId")).intValue(), null));
      refs.add(new Reference("interactionservices", ((Number) row.get("interactionId")).intValue(), null));
    }
    return result("findAccessibleInteractionLogs", Map.of("totalLogs", total, "distinctClients", clients,
        "dateField", "interactionlogs.createddate", "fromDate", value(input.fromDate), "toDate", value(input.toDate),
        "channel", input.channel == null ? "all channels" : input.channel,
        "logs", rows, "page", page, "size", size,
        "truncated", (long) page * size + rows.size() < total), refs);
  }

  private RecordList recordList(IdentityPolicy.Snapshot snapshot, JsonNode args, Integer focusedClient, String resource) {
    policy.require(snapshot, resource);
    RecordList input = read(args, RecordList.class);
    if (focusedClient != null && input.clientId != null && !focusedClient.equals(input.clientId))
      throw new ResponseStatusException(NOT_FOUND, "Record outside selected client scope");
    Integer clientId = focusedClient == null ? input.clientId : focusedClient;
    if (input.fromDate != null && input.toDate != null && input.toDate.isBefore(input.fromDate))
      throw new ResponseStatusException(BAD_REQUEST, "End date precedes start date");
    return new RecordList(clientId, input.query == null ? "" : input.query,
        input.page == null ? 0 : input.page, input.size == null ? 5 : input.size,
        input.status, input.fromDate, input.toDate);
  }

  private void bindClient(Scope scope, Integer clientId) {
    if (clientId != null) scope.client(clientId);
  }

  private void bindDateRange(Scope scope, String expression, LocalDate from, LocalDate to) {
    if (from != null) { scope.params.addValue("fromDate", from.atStartOfDay()); }
    if (to != null) { scope.params.addValue("toDate", to.plusDays(1).atStartOfDay()); }
  }

  private String dateWhere(String expression, LocalDate from, LocalDate to) {
    return (from == null ? "" : " and " + expression + ">=:fromDate")
        + (to == null ? "" : " and " + expression + "<:toDate");
  }

  private String pattern(String text) {
    return "%" + (text == null ? "" : text.toLowerCase(Locale.ROOT)
        .replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_")) + "%";
  }

  private String value(Object value) {
    return value == null ? "not specified" : value.toString();
  }

  private Result contracts(Identity identity, IdentityPolicy.Snapshot snapshot, JsonNode args, Integer focusedClient) {
    RecordList input = recordList(snapshot, args, focusedClient, "contracts");
    Scope scope = new Scope(snapshot); bindClient(scope, input.clientId);
    bindDateRange(scope, "ct.datestarted", input.fromDate, input.toDate);
    String where = " where c.isactive=true" + (input.clientId == null ? "" : " and c.id=:clientId")
        + (input.status == null ? "" : " and ct.status=:status")
        + dateWhere("ct.datestarted", input.fromDate, input.toDate);
    if (input.status != null) scope.params.addValue("status", input.status);
    LocalDate asOf = LocalDate.now(timeZone);
    scope.params.addValue("dayStart", asOf.atStartOfDay()).addValue("dayEnd", asOf.plusDays(1).atStartOfDay());
    long total = scope.count("select count(distinct ct.id) from contracts ct join clients c on c.id=ct.clientid" + where);
    long live = scope.count("select count(distinct ct.id) from contracts ct join clients c on c.id=ct.clientid" + where
        + " and ct.status=0 and ct.datestarted<:dayEnd and ct.datefinished>=:dayStart");
    var byType = scope.rows("select coalesce(t.description,'Unspecified') as contractType,count(distinct ct.id) as count "
        + "from contracts ct join clients c on c.id=ct.clientid left join contracttypes t on t.id=ct.type" + where
        + " group by t.description order by count desc,contractType");
    scope.params.addValue("limit", input.size).addValue("offset", (long) input.page * input.size);
    var rows = scope.rows("select ct.id,c.id as clientId,c.clientname as client,t.description as contractType,ct.status,"
        + "ct.datestarted as starts,ct.datefinished as date,ct.contractvalue as value,cu.code as currency,"
        + "(ct.status=0 and ct.datestarted<:dayEnd and ct.datefinished>=:dayStart) as activeToday "
        + "from contracts ct join clients c on c.id=ct.clientid left join contracttypes t on t.id=ct.type "
        + "left join currency cu on cu.id=ct.currency" + where
        + " order by ct.datefinished desc,ct.id limit :limit offset :offset");
    var refs = new ArrayList<>(refs("contracts", rows, "date"));
    for (var row : rows) refs.add(new Reference("clients", ((Number)row.get("clientId")).intValue(), null));
    return result("findAccessibleContracts", Map.of("total",total,"activeToday",live,"byContractType",byType,
        "contracts",rows,"page",input.page,"size",input.size,"asOfDate",asOf.toString(),"timeZone",timeZone.getId(),"truncated",(long)input.page*input.size+rows.size()<total,
        "appliedFilters",Map.of("clientId",input.clientId==null?"all accessible clients":input.clientId,
            "status",input.status==null?"all statuses":input.status,"fromDate",value(input.fromDate),"toDate",value(input.toDate))),refs);
  }

  private Result contacts(Identity identity, IdentityPolicy.Snapshot snapshot, JsonNode args, Integer focusedClient) {
    RecordList input = recordList(snapshot, args, focusedClient, "contactclients");
    Scope scope = new Scope(snapshot); bindClient(scope, input.clientId);
    scope.params.addValue("query",pattern(input.query));
    String where = " where cc.isactive=true and c.isactive=true and lower(concat_ws(' ',cc.name,cc.surname,c.clientname)) like :query"
        + (input.clientId==null?"":" and c.id=:clientId");
    long total=scope.count("select count(distinct cc.id) from contactclients cc join clients c on c.id=cc.clientid"+where);
    scope.params.addValue("limit",input.size).addValue("offset",(long)input.page*input.size);
    var rows=scope.rows("select cc.id,c.id as clientId,c.clientname as client,cc.name,cc.surname,cc.position,"
        +"cc.departament as department,cc.email,cc.officenumber as phone,cc.mobilephone,cc.createddate as date "
        +"from contactclients cc join clients c on c.id=cc.clientid"+where+" order by c.clientname,cc.name,cc.surname,cc.id limit :limit offset :offset");
    var refs=new ArrayList<>(refs("contactclients",rows,"date"));
    for(var row:rows)refs.add(new Reference("clients",((Number)row.get("clientId")).intValue(),null));
    return result("findClientContacts",Map.of("total",total,"contacts",rows,"page",input.page,"size",input.size,
        "truncated",(long)input.page*input.size+rows.size()<total,"clientId",input.clientId==null?"all accessible clients":input.clientId),refs);
  }

  private Result interactions(Identity identity, IdentityPolicy.Snapshot snapshot, JsonNode args, Integer focusedClient) {
    RecordList input=recordList(snapshot,args,focusedClient,"interactionservices");
    Scope scope=new Scope(snapshot);bindClient(scope,input.clientId);scope.params.addValue("query",pattern(input.query));
    String where=" where i.isactive=true and cc.isactive=true and c.isactive=true and lower(coalesce(i.userdescription,'')) like :query"
        +(input.clientId==null?"":" and c.id=:clientId")+(input.status==null?"":" and i.status=:status")
        +dateWhere("i.datestarted",input.fromDate,input.toDate);
    if(input.status!=null)scope.params.addValue("status",input.status);
    bindDateRange(scope,"i.datestarted",input.fromDate,input.toDate);
    String from=" from interactionservices i join contactclients cc on cc.id=i.clientcontactid join clients c on c.id=cc.clientid ";
    long total=scope.count("select count(distinct i.id)"+from+where);
    scope.params.addValue("limit",input.size).addValue("offset",(long)input.page*input.size);
    var rows=scope.rows("select i.id,c.id as clientId,c.clientname as client,cc.name||' '||cc.surname as contact,"
        +"i.userdescription as description,i.datestarted as date,i.datefinished as finish,i.status,i.period as hours,"
        +"a.aimdescription as aim,cat.description as category,p.priorityname as priority "
        +from+"left join aims a on a.id=i.aimid left join interactioncategories cat on cat.id=i.categoryid "
        +"left join priorities p on p.id=i.priority"+where+" order by i.datestarted desc,i.id desc limit :limit offset :offset");
    var refs=new ArrayList<>(refs("interactionservices",rows,"date"));
    for(var row:rows)refs.add(new Reference("clients",((Number)row.get("clientId")).intValue(),null));
    return result("findAccessibleInteractions",Map.of("total",total,"interactions",rows,"page",input.page,"size",input.size,
        "truncated",(long)input.page*input.size+rows.size()<total,"fromDate",value(input.fromDate),"toDate",value(input.toDate),
        "clientId",input.clientId==null?"all accessible clients":input.clientId,"status",input.status==null?"all statuses":input.status),refs);
  }

  private Result requests(Identity identity, IdentityPolicy.Snapshot snapshot, JsonNode args, Integer focusedClient) {
    RecordList input=recordList(snapshot,args,focusedClient,"requests");
    Scope scope=new Scope(snapshot);bindClient(scope,input.clientId);scope.params.addValue("query",pattern(input.query));
    String where=" where r.isactive=true and cc.isactive=true and c.isactive=true and lower(coalesce(r.description,'')) like :query"
        +(input.clientId==null?"":" and c.id=:clientId")+(input.status==null?"":" and r.status=:status")
        +dateWhere("r.createddate",input.fromDate,input.toDate);
    if(input.status!=null)scope.params.addValue("status",input.status);bindDateRange(scope,"r.createddate",input.fromDate,input.toDate);
    String from=" from requests r join contactclients cc on cc.id=r.clientcontactid join clients c on c.id=cc.clientid ";
    long total=scope.count("select count(distinct r.id)"+from+where);
    scope.params.addValue("limit",input.size).addValue("offset",(long)input.page*input.size);
    var rows=scope.rows("select r.id,c.id as clientId,c.clientname as client,cc.name||' '||cc.surname as contact,"
        +"left(r.description,160) as description,r.createddate as date,r.status,cl.claimdescription as claim,p.priorityname as priority,"
        +"u.name||' '||u.surname as owner"+from+"left join claims cl on cl.id=r.claimid left join priorities p on p.id=r.priority "
        +"left join users u on u.id=r.userid"+where+" order by r.createddate desc,r.id desc limit :limit offset :offset");
    var refs=new ArrayList<>(refs("requests",rows,"date"));for(var row:rows)refs.add(new Reference("clients",((Number)row.get("clientId")).intValue(),null));
    return result("findAccessibleRequests",Map.of("total",total,"requests",rows,"page",input.page,"size",input.size,
        "truncated",(long)input.page*input.size+rows.size()<total,"fromDate",value(input.fromDate),"toDate",value(input.toDate),
        "clientId",input.clientId==null?"all accessible clients":input.clientId),refs);
  }

  private Result tasks(Identity identity, IdentityPolicy.Snapshot snapshot, JsonNode args) {
    policy.require(snapshot,"interactionservices");
    Scope scope=new Scope(snapshot);scope.params.addValue("userId",identity.userId());
    long total=scope.count("select count(distinct a.id) from assigns a join interactionservices i on i.id=a.interactionid where a.userid=:userId and a.isactive=true and i.isactive=true");
    scope.params.addValue("limit",5).addValue("offset",0);
    var rows=scope.rows("select a.id,i.id as interactionId,c.id as clientId,c.clientname as client,"
        +"i.userdescription as task,i.datestarted as date,i.datefinished as finish,i.status "
        +"from assigns a join interactionservices i on i.id=a.interactionid join contactclients cc on cc.id=i.clientcontactid "
        +"join clients c on c.id=cc.clientid where a.userid=:userId and a.isactive=true and i.isactive=true "
        +"order by i.datestarted,a.id limit :limit offset :offset");
    var refs=new ArrayList<>(refs("assigns",rows,"date"));for(var row:rows)refs.add(new Reference("interactionservices",((Number)row.get("interactionId")).intValue(),String.valueOf(row.get("date"))));
    return result("findMyTasks",Map.of("total",total,"tasks",rows,"page",0,"size",5,"truncated",total>rows.size(),"assignedToAuthenticatedUser",true),refs);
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
