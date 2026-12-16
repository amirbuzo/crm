package com.infocrm.ai;

import static org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.sql.Timestamp;
import java.time.*;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.*;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/** Typed, parameterized PostgreSQL read operations for the loopback-only anonymous agent route. */
@Component
public class AgentReadTools {
  public record Evidence(String tool, Map<String, Object> result) {}

  private enum Kind { TEXT, INTEGER, NUMBER, DATE, BOOLEAN }
  private record Field(String expression, Kind kind) {}
  private record Dataset(String from, String id, String active, Map<String, Field> fields,
      List<String> defaults, Set<String> schemaColumns) {}

  private final NamedParameterJdbcTemplate jdbc;
  private final JdbcTemplate plain;
  private final ObjectMapper mapper;
  private final ZoneId timeZone;
  private final Map<String, Dataset> datasets;

  public AgentReadTools(JdbcTemplate jdbc, ObjectMapper mapper,
      @org.springframework.beans.factory.annotation.Value("${AI_TIME_ZONE:UTC}") String timeZone) {
    this.jdbc = new NamedParameterJdbcTemplate(jdbc);
    this.plain = jdbc;
    this.mapper = mapper;
    this.timeZone = ZoneId.of(timeZone);
    this.datasets = datasets();
  }

  @Transactional(readOnly = true)
  public Evidence execute(String tool, JsonNode args) {
    try {
      return switch (tool) {
        case "countPotentialClients" -> countProspects(args);
        case "countInteractionLogs" -> countLogs(args);
        case "countActiveContracts" -> countContracts(args);
        case "findClientByNipt" -> findByNipt(args);
        case "searchClientsByLocation" -> clientsAtLocation(args);
        case "findClientsWithActiveContractsAndNoRecentInteractions" -> noRecentActivity(args);
        case "queryCrm" -> queryCrm(args);
        default -> throw unavailable("Unknown read tool");
      };
    } catch (ResponseStatusException ex) {
      throw ex;
    } catch (Exception ex) {
      // Do not log arguments, which may contain NIPT, NID-like values, or other identifiers.
      throw unavailable("CRM query failed; no result was returned");
    }
  }

  private Evidence countProspects(JsonNode a) {
    LocalDate from = date(a, "fromDate", null), to = date(a, "toDate", null);
    range(from, to);
    Integer status = integer(a, "status", null);
    if (status != null && status < 0 || status != null && status > 2) throw unavailable("Unknown prospect status");
    var p = new MapSqlParameterSource();
    String where = "p.isactive=true";
    where += datePredicate(p, "p.createddate", from, to, "prospect");
    if (status != null) { where += " and p.status=:status"; p.addValue("status", status); }
    long total = jdbc.queryForObject("select count(distinct p.id) from public.potentialclients p where " + where, p, Long.class);
    return new Evidence("countPotentialClients", Map.of("count", total, "entity", "prospect rows", "status", status == null ? "all CRM prospect stages" : statusLabel(status), "dateField", "createddate", "fromDate", value(from), "toDate", value(to), "duplicates", "distinct potentialclients.id", "archivedIncluded", false));
  }

  private Evidence countLogs(JsonNode a) {
    LocalDate from = date(a, "fromDate", null), to = date(a, "toDate", null);
    range(from, to);
    Integer clientId = integer(a, "clientId", null), channel = integer(a, "channel", null);
    if (channel != null && (channel < 0 || channel > 2)) throw unavailable("Unknown interaction channel");
    boolean clients = "clients".equals(a.path("metric").asText("logs"));
    var p = new MapSqlParameterSource();
    String where = "l.isactive=true and i.isactive=true and cc.isactive=true and c.isactive=true";
    where += datePredicate(p, "l.createddate", from, to, "log");
    if (clientId != null) { where += " and c.id=:clientId"; p.addValue("clientId", clientId); }
    if (channel != null) { where += " and i.place=:channel"; p.addValue("channel", channel); }
    String id = clients ? "c.id" : "l.id";
    long count = jdbc.queryForObject("select count(distinct " + id + ") from public.interactionlogs l join public.interactionservices i on i.id=l.interactionid join public.contactclients cc on cc.id=i.clientcontactid join public.clients c on c.id=cc.clientid where " + where, p, Long.class);
    return new Evidence("countInteractionLogs", Map.of("count", count, "metric", clients ? "distinct clients with interaction logs" : "distinct interaction log records", "dateField", "interactionlogs.createddate", "fromDate", value(from), "toDate", value(to), "clientId", value(clientId), "channel", channelLabel(channel), "duplicates", clients ? "distinct clients.id" : "distinct interactionlogs.id", "archivedIncluded", false));
  }

  private Evidence countContracts(JsonNode a) {
    LocalDate asOf = date(a, "asOfDate", LocalDate.now(timeZone));
    Integer clientId = integer(a, "clientId", null);
    LocalDateTime start = asOf.atStartOfDay(), end = asOf.plusDays(1).atStartOfDay();
    var p = new MapSqlParameterSource().addValue("start", Timestamp.valueOf(start)).addValue("end", Timestamp.valueOf(end));
    String where = "ct.isactive=true and c.isactive=true and ct.status=0 and ct.datestarted<:end and ct.datefinished>=:start";
    if (clientId != null) { where += " and c.id=:clientId"; p.addValue("clientId", clientId); }
    String from = " from public.contracts ct join public.clients c on c.id=ct.clientid where " + where;
    long contracts = jdbc.queryForObject("select count(distinct ct.id)" + from, p, Long.class);
    long clients = jdbc.queryForObject("select count(distinct c.id)" + from, p, Long.class);
    var rows = jdbc.queryForList("select distinct ct.id,c.id as clientId,c.clientname as client,ct.datestarted,ct.datefinished,ct.status from public.contracts ct join public.clients c on c.id=ct.clientid where " + where + " order by ct.id limit 25", p);
    normalize(rows);
    return new Evidence("countActiveContracts", Map.of("contractCount", contracts, "distinctClientCount", clients, "asOfDate", asOf.toString(), "timeZone", timeZone.getId(), "rule", "status=0, active rows, and contract interval overlaps the local date", "contracts", rows, "truncated", contracts > rows.size(), "listLimit", 25, "archivedIncluded", false));
  }

  private Evidence findByNipt(JsonNode a) {
    String nipt = exactText(a, "nipt", 50);
    var p = new MapSqlParameterSource("nipt", nipt);
    long total=jdbc.queryForObject("select count(distinct id) from public.clients where isactive=true and nipt=:nipt",p,Long.class);
    var rows = jdbc.queryForList("select id,clientname as name from public.clients where isactive=true and nipt=:nipt order by id limit 26", p);
    boolean truncated = rows.size() > 25;
    if (truncated) rows = rows.subList(0, 25);
    return new Evidence("findClientByNipt", Map.of("matches", rows, "matchCount", total, "exact", true, "normalization", "exact stored-string equality; no case or character normalization; leading zeros are preserved", "identifierValueReturned", false, "truncated", truncated));
  }

  private Evidence clientsAtLocation(JsonNode a) {
    String location = requiredText(a, "location", 120);
    int page = page(a), size = size(a);
    var p = locationParams(location).addValue("limit", size).addValue("offset", (long) page * size);
    String from = " from public.clients c left join public.cities ci on ci.id=c.city left join public.states st on st.id=ci.stateid where c.isactive=true and (lower(coalesce(c.address,'')) like :location or lower(coalesce(ci.description,'')) like :location or lower(coalesce(st.description,'')) like :location)";
    long total = jdbc.queryForObject("select count(distinct c.id)" + from, p, Long.class);
    var rows = jdbc.queryForList("select distinct c.id,c.clientname as name,c.address,ci.description as city,st.description as state" + from + " order by c.clientname,c.id limit :limit offset :offset", p);
    return new Evidence("searchClientsByLocation", Map.of("total", total, "rows", rows, "page", page, "size", size, "truncated", (long) page * size + rows.size() < total, "searchFields", List.of("clients.address", "cities.description", "states.description"), "location", location));
  }

  private Evidence noRecentActivity(JsonNode a) {
    String location = a.path("location").asText("").trim();
    int days = integer(a, "days", 30), page = page(a), size = size(a);
    if (days < 1 || days > 365) throw unavailable("days must be between 1 and 365");
    LocalDate asOf = date(a, "asOfDate", LocalDate.now(timeZone));
    LocalDateTime through = asOf.plusDays(1).atStartOfDay(), fromDate = asOf.minusDays(days - 1L).atStartOfDay();
    var p = new MapSqlParameterSource().addValue("fromDate", Timestamp.valueOf(fromDate)).addValue("toDate", Timestamp.valueOf(through)).addValue("dateStart", Timestamp.valueOf(asOf.atStartOfDay())).addValue("dateEnd", Timestamp.valueOf(through)).addValue("limit", size).addValue("offset", (long) page * size);
    String locationSql = "";
    if (!location.isBlank()) { locationSql = " and (lower(coalesce(c.address,'')) like :location or lower(coalesce(ci.description,'')) like :location or lower(coalesce(st.description,'')) like :location)"; p.addValue("location", pattern(location)); }
    String from = " from public.clients c left join public.cities ci on ci.id=c.city left join public.states st on st.id=ci.stateid where c.isactive=true" + locationSql + " and exists(select 1 from public.contracts ct where ct.clientid=c.id and ct.isactive=true and ct.status=0 and ct.datestarted<:dateEnd and ct.datefinished>=:dateStart) and not exists(select 1 from public.interactionservices i join public.contactclients cc on cc.id=i.clientcontactid where cc.clientid=c.id and cc.isactive=true and i.isactive=true and i.datestarted>=:fromDate and i.datestarted<:toDate)";
    long total = jdbc.queryForObject("select count(distinct c.id)" + from, p, Long.class);
    var rows = jdbc.queryForList("select distinct c.id,c.clientname as name,c.address,ci.description as city,st.description as state" + from + " order by c.clientname,c.id limit :limit offset :offset", p);
    return new Evidence("findClientsWithActiveContractsAndNoRecentInteractions", Map.ofEntries(
        Map.entry("total",total),Map.entry("rows",rows),Map.entry("fromDate",fromDate.toLocalDate().toString()),
        Map.entry("throughDate",asOf.toString()),Map.entry("asOfDate",asOf.toString()),Map.entry("timeZone",timeZone.getId()),
        Map.entry("days",days),Map.entry("location",location.isBlank()?"all locations":location),
        Map.entry("truncated",(long)page*size+rows.size()<total),Map.entry("page",page),Map.entry("size",size),
        Map.entry("definition","active contract status 0 overlaps as-of date; no active interactionservices row starts in the recent date window")));
  }

  private Evidence queryCrm(JsonNode a) {
    String datasetName = requiredText(a, "dataset", 40);
    Dataset dataset = datasets.get(datasetName);
    if (dataset == null) throw unavailable("Dataset is not in the approved CRM catalog");
    Set<String> existing = new HashSet<>(plain.queryForList("select table_name||'.'||column_name from information_schema.columns where table_schema='public'", String.class));
    if (!existing.containsAll(dataset.schemaColumns())) throw unavailable("Configured dataset does not match the live application catalog");
    List<String> fields = strings(a.path("fields"), dataset.defaults(), 8);
    for (String field : fields) if (!dataset.fields().containsKey(field)) throw unavailable("Field is not in the approved CRM catalog");
    List<JsonNode> filters = new ArrayList<>();
    if (a.path("filters").isArray()) a.path("filters").forEach(filters::add);
    if (filters.size() > 6) throw unavailable("At most six filters are allowed");
    var params = new MapSqlParameterSource();
    List<String> clauses = new ArrayList<>(List.of(dataset.active()));
    int index = 0;
    for (JsonNode filter : filters) clauses.add(filterSql(dataset, filter, params, index++));
    String where = String.join(" and ", clauses);
    String aggregate = a.path("aggregate").asText("");
    if (!Set.of("", "count", "countDistinctClients", "sum").contains(aggregate)) throw unavailable("Unsupported aggregate");
    int page = page(a), size = size(a);
    List<String> selectFields = new ArrayList<>(fields);
    if (selectFields.isEmpty()) selectFields.addAll(dataset.defaults());
    List<String> groupBy = strings(a.path("groupBy"), List.of(), 2);
    for (String field : groupBy) if (!dataset.fields().containsKey(field)) throw unavailable("Group field is not in the approved CRM catalog");
    if (aggregate.isBlank()) {
      if (!groupBy.isEmpty()) throw unavailable("groupBy requires an aggregate");
      String select = selectFields.stream().map(f -> dataset.fields().get(f).expression() + " as \"" + f + "\"").reduce((x,y)->x+","+y).orElseThrow();
      params.addValue("limit", size).addValue("offset", (long) page * size);
      long total = jdbc.queryForObject("select count(distinct " + dataset.id() + ") from " + dataset.from() + " where " + where, params, Long.class);
      var rows = jdbc.queryForList("select distinct " + select + " from " + dataset.from() + " where " + where + " order by " + dataset.id() + " limit :limit offset :offset", params);
      normalize(rows);
      return new Evidence("queryCrm", Map.of("dataset", datasetName, "total", total, "rows", rows, "page", page, "size", size, "truncated", (long) page * size + rows.size() < total, "filters", filterDescriptions(filters), "aggregation", "none"));
    }
    String aggregateExpr;
    if (aggregate.equals("countDistinctClients")) {
      String clientExpr=dataset.fields().containsKey("clientId")?dataset.fields().get("clientId").expression():datasetName.equals("clients")?dataset.id():null;
      if(clientExpr==null)throw unavailable("This dataset has no client key for distinct-client aggregation");
      aggregateExpr="count(distinct "+clientExpr+")";
    } else if (aggregate.equals("sum")) {
      String field=requiredText(a,"aggregateField",60); Field f=dataset.fields().get(field);
      if(f==null||!(f.kind()==Kind.INTEGER||f.kind()==Kind.NUMBER))throw unavailable("Sum requires an approved numeric field");
      aggregateExpr="coalesce(sum("+f.expression()+"),0)";
    } else aggregateExpr="count(distinct "+dataset.id()+")";
    if(groupBy.isEmpty()) {
      Object value=aggregate.equals("sum")?jdbc.queryForObject("select "+aggregateExpr+" from "+dataset.from()+" where "+where,params,java.math.BigDecimal.class):jdbc.queryForObject("select "+aggregateExpr+" from "+dataset.from()+" where "+where,params,Long.class);
      return new Evidence("queryCrm", Map.of("dataset", datasetName, "aggregate", aggregate, "aggregateField", a.path("aggregateField").asText(""), "value", value, "filters", filterDescriptions(filters), "truncated", false));
    }
    String groups=groupBy.stream().map(f->dataset.fields().get(f).expression()).reduce((x,y)->x+","+y).orElseThrow();
    String selectGroups=groupBy.stream().map(f->dataset.fields().get(f).expression()+" as \""+f+"\"").reduce((x,y)->x+","+y).orElseThrow();
    String grouped="select "+groups+" from "+dataset.from()+" where "+where+" group by "+groups;
    long total=jdbc.queryForObject("select count(*) from ("+grouped+") grouped_rows",params,Long.class);
    params.addValue("limit",size).addValue("offset",(long)page*size);
    var rows=jdbc.queryForList("select "+selectGroups+","+aggregateExpr+" as value from "+dataset.from()+" where "+where+" group by "+groups+" order by "+groups+" limit :limit offset :offset",params);
    normalize(rows);
    return new Evidence("queryCrm",Map.of("dataset",datasetName,"aggregate",aggregate,"total",total,"rows",rows,"page",page,"size",size,"truncated",(long)page*size+rows.size()<total,"filters",filterDescriptions(filters)));
  }

  private String filterSql(Dataset d, JsonNode f, MapSqlParameterSource p, int n) {
    String name = requiredText(f, "field", 60), op = requiredText(f, "operator", 10), value = requiredText(f, "value", 250);
    Field field = d.fields().get(name);
    if (field == null || !Set.of("eq", "contains", "gt", "gte", "lt", "lte").contains(op)) throw unavailable("Filter is outside the approved catalog");
    String key = "f" + n;
    if (op.equals("contains")) {
      if (field.kind() != Kind.TEXT) throw unavailable("contains requires a text field");
      p.addValue(key, pattern(value)); return "lower(cast(" + field.expression() + " as text)) like :" + key + " escape '\\'";
    }
    Object bound = bind(field.kind(), value);
    p.addValue(key, bound);
    String sqlOp = switch (op) { case "eq" -> "="; case "gt" -> ">"; case "gte" -> ">="; case "lt" -> "<"; case "lte" -> "<="; default -> throw unavailable("Invalid operator"); };
    return field.expression() + sqlOp + ":" + key;
  }

  private Object bind(Kind kind, String value) {
    try { return switch (kind) { case TEXT -> value; case INTEGER -> Integer.valueOf(value); case NUMBER -> new java.math.BigDecimal(value); case DATE -> LocalDate.parse(value); case BOOLEAN -> Boolean.valueOf(value); }; }
    catch (Exception ex) { throw unavailable("Filter value does not match the CRM field type"); }
  }

  private List<Map<String,Object>> filterDescriptions(List<JsonNode> filters) {
    return filters.stream().map(f -> Map.<String,Object>of("field", f.path("field").asText(), "operator", f.path("operator").asText(), "value", "redacted")).toList();
  }

  private Map<String, Dataset> datasets() {
    Map<String,Dataset> m = new LinkedHashMap<>();
    add(m,"clients","public.clients c left join public.cities ci on ci.id=c.city left join public.states st on st.id=ci.stateid","c.id","c.isactive=true",List.of("id","name","city","state"), fields("id|c.id|INTEGER","name|c.clientname|TEXT","legalStatus|c.legalstatus|TEXT","phone|c.phone|TEXT","mobilePhone|c.mobilephone|TEXT","email|c.email|TEXT","address|c.address|TEXT","city|ci.description|TEXT","state|st.description|TEXT","createdDate|c.createddate|DATE","clientSince|c.clientsincedate|DATE","active|c.isactive|BOOLEAN"),Set.of("clients.id","clients.clientname","clients.isactive","clients.city","clients.address","clients.legalstatus","clients.phone","clients.mobilephone","clients.email","clients.createddate","clients.clientsincedate","cities.id","cities.description","cities.stateid","states.id","states.description"));
    add(m,"prospects","public.potentialclients p","p.id","p.isactive=true",List.of("id","name","status","createdDate"),fields("id|p.id|INTEGER","name|p.name|TEXT","status|p.status|INTEGER","address|p.address|TEXT","email|p.email|TEXT","phone|p.phone|TEXT","createdDate|p.createddate|DATE","active|p.isactive|BOOLEAN"),Set.of("potentialclients.id","potentialclients.name","potentialclients.status","potentialclients.address","potentialclients.email","potentialclients.phone","potentialclients.createddate","potentialclients.isactive"));
    add(m,"contracts","public.contracts ct join public.clients c on c.id=ct.clientid left join public.currency cu on cu.id=ct.currency","ct.id","ct.isactive=true and c.isactive=true",List.of("id","clientId","clientName","status","startDate","endDate"),fields("id|ct.id|INTEGER","clientId|c.id|INTEGER","clientName|c.clientname|TEXT","status|ct.status|INTEGER","startDate|ct.datestarted|DATE","endDate|ct.datefinished|DATE","value|ct.contractvalue|NUMBER","currency|cu.code|TEXT","active|ct.isactive|BOOLEAN"),Set.of("contracts.id","contracts.clientid","contracts.status","contracts.datestarted","contracts.datefinished","contracts.contractvalue","contracts.currency","contracts.isactive","clients.id","clients.clientname","clients.isactive","currency.id","currency.code"));
    add(m,"interactionLogs","public.interactionlogs l join public.interactionservices i on i.id=l.interactionid join public.contactclients cc on cc.id=i.clientcontactid join public.clients c on c.id=cc.clientid","l.id","l.isactive=true and i.isactive=true and cc.isactive=true and c.isactive=true",List.of("id","clientId","clientName","createdDate","status"),fields("id|l.id|INTEGER","interactionId|i.id|INTEGER","clientId|c.id|INTEGER","clientName|c.clientname|TEXT","createdDate|l.createddate|DATE","status|l.interactionstatus|INTEGER","hours|l.timeperiod|NUMBER","note|l.note|TEXT","channel|i.place|INTEGER"),Set.of("interactionlogs.id","interactionlogs.interactionid","interactionlogs.createddate","interactionlogs.interactionstatus","interactionlogs.timeperiod","interactionlogs.note","interactionlogs.isactive","interactionservices.id","interactionservices.clientcontactid","interactionservices.isactive","interactionservices.place","contactclients.id","contactclients.clientid","contactclients.isactive","clients.id","clients.clientname","clients.isactive"));
    add(m,"interactions","public.interactionservices i join public.contactclients cc on cc.id=i.clientcontactid join public.clients c on c.id=cc.clientid","i.id","i.isactive=true and cc.isactive=true and c.isactive=true",List.of("id","clientId","clientName","startDate","status"),fields("id|i.id|INTEGER","clientId|c.id|INTEGER","clientName|c.clientname|TEXT","startDate|i.datestarted|DATE","endDate|i.datefinished|DATE","status|i.status|INTEGER","channel|i.place|INTEGER","description|i.userdescription|TEXT"),Set.of("interactionservices.id","interactionservices.clientcontactid","interactionservices.datestarted","interactionservices.datefinished","interactionservices.status","interactionservices.place","interactionservices.userdescription","interactionservices.isactive","contactclients.id","contactclients.clientid","contactclients.isactive","clients.id","clients.clientname","clients.isactive"));
    return Collections.unmodifiableMap(m);
  }

  private static Map<String,Field> fields(String... definitions) {
    var m = new LinkedHashMap<String,Field>();
    for (String d : definitions) { String[] p=d.split("\\|"); m.put(p[0],new Field(p[1],Kind.valueOf(p[2]))); }
    return Collections.unmodifiableMap(m);
  }

  private static void add(Map<String,Dataset> m,String name,String from,String id,String active,List<String> defaults,Map<String,Field> fields,Set<String> columns) {
    m.put(name,new Dataset(from,id,active,fields,defaults,columns));
  }

  private LocalDate date(JsonNode a,String key,LocalDate fallback) { if(a.path(key).isMissingNode()||a.path(key).isNull()||a.path(key).asText().isBlank())return fallback; try{return LocalDate.parse(a.path(key).asText());}catch(Exception ex){throw unavailable("Invalid date");} }
  private Integer integer(JsonNode a,String key,Integer fallback) { if(a.path(key).isMissingNode()||a.path(key).isNull()||a.path(key).asText().isBlank())return fallback; if(!a.path(key).canConvertToInt())throw unavailable("Invalid integer"); return a.path(key).asInt(); }
  private String requiredText(JsonNode a,String key,int max) { String s=a.path(key).asText("").trim(); if(s.isBlank()||s.length()>max)throw unavailable("Missing or oversized tool value"); return s; }
  private String exactText(JsonNode a,String key,int max) { String s=a.path(key).asText(""); if(s.isBlank()||s.length()>max)throw unavailable("Missing or oversized tool value"); return s; }
  private List<String> strings(JsonNode n,List<String> fallback,int max) { if(!n.isArray())return fallback; if(n.size()>max)throw unavailable("Too many selected fields"); var v=new ArrayList<String>();n.forEach(x->{if(!x.isTextual())throw unavailable("Invalid selected field");v.add(x.asText());});return v; }
  private int page(JsonNode a) { int n=integer(a,"page",0); if(n<0||n>1000)throw unavailable("Invalid page");return n; }
  private int size(JsonNode a) { int n=integer(a,"size",25); if(n<1||n>25)throw unavailable("Invalid page size");return n; }
  private MapSqlParameterSource locationParams(String location) { return new MapSqlParameterSource("location",pattern(location)); }
  private String pattern(String text) { return "%"+text.toLowerCase(Locale.ROOT).replace("\\","\\\\").replace("%","\\%").replace("_","\\_")+"%"; }
  private String datePredicate(MapSqlParameterSource p,String expression,LocalDate from,LocalDate to,String prefix) { String s="";if(from!=null){p.addValue(prefix+"From",Timestamp.valueOf(from.atStartOfDay()));s+=" and "+expression+">= :"+prefix+"From";}if(to!=null){p.addValue(prefix+"To",Timestamp.valueOf(to.plusDays(1).atStartOfDay()));s+=" and "+expression+"< :"+prefix+"To";}return s; }
  private void range(LocalDate from,LocalDate to) { if(from!=null&&to!=null&&to.isBefore(from))throw unavailable("End date precedes start date");if(from!=null&&to!=null&&to.isAfter(from.plusYears(10)))throw unavailable("Date range is too broad"); }
  private String value(Object o) { return o==null?"not specified":o.toString(); }
  private String statusLabel(int n) { return switch(n){case 0->"Unknown";case 1->"Early stage";case 2->"Mature";default->"unknown";}; }
  private String channelLabel(Integer n) { if(n==null)return "all channels";return switch(n){case 0->"Online";case 1->"Into Office";case 2->"Outside Office";default->"unknown";}; }
  private void normalize(List<Map<String,Object>> rows) { for(var row:rows)row.replaceAll((k,v)->v instanceof Timestamp t?t.toLocalDateTime().toString():v); }
  private ResponseStatusException unavailable(String message) { return new ResponseStatusException(SERVICE_UNAVAILABLE,message); }
}
