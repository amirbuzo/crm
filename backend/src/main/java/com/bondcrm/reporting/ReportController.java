package com.bondcrm.reporting;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.core.Authentication;
import org.springframework.http.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.transaction.annotation.Transactional;
import java.time.*;
import java.sql.*;
import java.util.*;
import static org.springframework.http.HttpStatus.*;

@RestController @RequestMapping("/api")
public class ReportController {
    public record Definition(String id,String title,String group,String description,String sql,String chart,String legacyAsset) {}
    public record Column(String key,String label,boolean numeric) {}
    final JdbcTemplate jdbc;final NamedParameterJdbcTemplate named;final List<Definition> definitions;
    public ReportController(JdbcTemplate jdbc,ObjectMapper mapper)throws Exception {
        this.jdbc=jdbc;this.named=new NamedParameterJdbcTemplate(jdbc);
        try(var stream=new ClassPathResource("reports.json").getInputStream()){definitions=mapper.readValue(stream,new TypeReference<List<Definition>>(){});}
    }
    void admin(Authentication a){if(a.getAuthorities().stream().noneMatch(x->x.getAuthority().equals("ROLE_ADMIN")))throw new ResponseStatusException(FORBIDDEN,"Administrator required");}
    @GetMapping("/reports/catalog") public Object catalog(Authentication a){admin(a);return definitions.stream().map(d->Map.of("id",d.id,"title",d.title,"group",d.group,"description",d.description,"legacyAsset",d.legacyAsset,"chart",d.chart)).toList();}
    @GetMapping("/reports") public Object reports(Authentication a){admin(a);return definitions.stream().map(Definition::id).toList();}
    @GetMapping("/reports/options") @Transactional(readOnly=true)
    public Object options(@RequestParam String type,@RequestParam(defaultValue="")String q,@RequestParam(defaultValue="0")int page,@RequestParam(defaultValue="20")int size,Authentication auth){
        admin(auth);if(page<0||page>100000||size<1||size>50)throw new ResponseStatusException(BAD_REQUEST,"Invalid option pagination");if(q.length()>200)throw new ResponseStatusException(BAD_REQUEST,"Search text is too long");
        String table,where,select,order;
        if(type.equals("clients")){table="clients";where="isactive=true and lower(clientname) like :search";select="id,clientname as label";order="clientname,id";}
        else if(type.equals("owners")){table="users";where="isactive=true and lower(concat_ws(' ',name,surname)) like :search";select="id,concat_ws(' ',name,surname) as label";order="label,id";}
        else throw new ResponseStatusException(BAD_REQUEST,"Unknown report filter");
        String pattern="%"+q.toLowerCase(Locale.ROOT).replace("\\","\\\\").replace("%","\\%").replace("_","\\_")+"%";var params=new MapSqlParameterSource().addValue("search",pattern).addValue("limit",size).addValue("offset",(long)page*size);
        long total=named.queryForObject("select count(*) from public."+table+" where "+where,params,Long.class);var items=named.queryForList("select "+select+" from public."+table+" where "+where+" order by "+order+" limit :limit offset :offset",params);
        return Map.of("items",items,"total",total,"page",page,"size",size,"totalPages",(total+size-1)/size,"hasNext",(long)(page+1)*size<total,"hasPrevious",page>0);
    }
    static final String CTE="""
      with clients as (select * from public.clients where isactive=true and (:clientId is null or id=:clientId) and (:userId is null or useridassistent=:userId)),
      contactclients as (select cc.* from public.contactclients cc join clients c on c.id=cc.clientid where cc.isactive=true),
      contracts as (select ct.* from public.contracts ct join clients c on c.id=ct.clientid where ct.isactive=true and ct.datestarted<:toDate and ct.datefinished>=:fromDate),
      interactionservices as (select i.* from public.interactionservices i join contactclients cc on cc.id=i.clientcontactid where i.isactive=true and i.datestarted>=:fromDate and i.datestarted<:toDate and (:userId is null or i.usermodified=:userId or exists(select 1 from public.assigns a where a.interactionid=i.id and a.userid=:userId and a.isactive=true))),
      interactionlogs as (select l.* from public.interactionlogs l join interactionservices i on i.id=l.interactionid where l.isactive=true and l.createddate>=:fromDate and l.createddate<:toDate and (:userId is null or l.userid=:userId)),
      requests as (select r.* from public.requests r join contactclients cc on cc.id=r.clientcontactid where r.isactive=true and r.createddate>=:fromDate and r.createddate<:toDate and (:userId is null or r.userid=:userId)),
      report_rows as (
      """;
    String label(String s){return Character.toUpperCase(s.charAt(0))+s.substring(1).replace('_',' ');}
    List<Column> columns(String sql,MapSqlParameterSource params){return named.query(sql+" select * from report_rows where false",params,rs->{List<Column> cols=new ArrayList<>();var meta=rs.getMetaData();for(int i=1;i<=meta.getColumnCount();i++){int t=meta.getColumnType(i);cols.add(new Column(meta.getColumnLabel(i),label(meta.getColumnLabel(i)),Set.of(Types.INTEGER,Types.BIGINT,Types.SMALLINT,Types.NUMERIC,Types.DECIMAL,Types.FLOAT,Types.DOUBLE,Types.REAL).contains(t)));}return cols;});}
    @GetMapping("/reports/{report}") @Transactional(readOnly=true)
    public ResponseEntity<?> run(@PathVariable String report,@RequestParam(defaultValue="json")String format,
      @RequestParam(required=false)LocalDate from,@RequestParam(required=false)LocalDate to,
      @RequestParam(required=false)Integer clientId,@RequestParam(required=false)Integer userId,@RequestParam(required=false)Integer recordId,
      @RequestParam(defaultValue="0")int page,@RequestParam(defaultValue="25")int size,@RequestParam(defaultValue="")String q,
      @RequestParam(defaultValue="")String sort,@RequestParam(defaultValue="asc")String direction,Authentication auth){
        admin(auth);var def=definitions.stream().filter(d->d.id.equals(report)).findFirst().orElseThrow(()->new ResponseStatusException(NOT_FOUND,"Unknown report"));
        if(page<0||page>100000||size<1||size>100||(!direction.equals("asc")&&!direction.equals("desc")))throw new ResponseStatusException(BAD_REQUEST,"Invalid pagination or sort direction");if(q.length()>256)throw new ResponseStatusException(BAD_REQUEST,"Search text is too long");
        if(from==null)from=report.equals("finishing_contracts")?LocalDate.now():LocalDate.of(1900,1,1);
        if(to==null)to=report.equals("finishing_contracts")?LocalDate.now().plusDays(30):LocalDate.of(2100,12,31);
        if(to.isBefore(from))throw new ResponseStatusException(BAD_REQUEST,"End date must follow start date");
        var params=new MapSqlParameterSource().addValue("fromDate",Timestamp.valueOf(from.atStartOfDay()),Types.TIMESTAMP).addValue("toDate",Timestamp.valueOf(to.plusDays(1).atStartOfDay()),Types.TIMESTAMP).addValue("clientId",clientId,Types.INTEGER).addValue("userId",userId,Types.INTEGER).addValue("recordId",recordId,Types.INTEGER).addValue("search","%"+q.toLowerCase(Locale.ROOT).replace("\\","\\\\").replace("%","\\%").replace("_","\\_")+"%");
        String cte=CTE;
        if(Set.of("client_analysis","client_priority","client_status","client_type").contains(report))cte=cte.replace("from public.clients where isactive=true", "from public.clients where isactive=true and clientsincedate>=:fromDate and clientsincedate<:toDate");
        String sql=cte+def.sql+") ";var cols=columns(sql,params);
        String where=" where lower(to_jsonb(report_rows)::text) like :search";
        if(sort.isBlank())sort=cols.get(0).key;
        final String order=sort;if(cols.stream().noneMatch(c->c.key.equals(order)))throw new ResponseStatusException(BAD_REQUEST,"Unknown sort column");
        String ordering=" order by \""+sort+"\" "+direction;
        long total=named.queryForObject(sql+"select count(*) from report_rows"+where,params,Long.class);
        if(format.equals("csv")){
            if(total>20000)throw new ResponseStatusException(PAYLOAD_TOO_LARGE,"Narrow the filters to export at most 20,000 rows");
            var rows=normalize(named.queryForList(sql+"select * from report_rows"+where+ordering,params));StringBuilder csv=new StringBuilder();csv.append(cols.stream().map(c->escape(c.label)).collect(java.util.stream.Collectors.joining(","))).append('\n');
            for(var row:rows)csv.append(cols.stream().map(c->escape(row.get(c.key))).collect(java.util.stream.Collectors.joining(","))).append('\n');
            return ResponseEntity.ok().header("Content-Disposition","attachment; filename=\""+report+".csv\"").contentType(MediaType.parseMediaType("text/csv;charset=UTF-8")).body(csv.toString());
        }
        if(!format.equals("json"))throw new ResponseStatusException(BAD_REQUEST,"Use json or csv");
        params.addValue("limit",size).addValue("offset",(long)page*size);
        var rows=normalize(named.queryForList(sql+"select * from report_rows"+where+ordering+" limit :limit offset :offset",params));
        Map<String,Object> summary=new LinkedHashMap<>();summary.put("records",total);
        for(var c:cols)if(c.numeric&&!Set.of("id","client_id","status","exchange_rate","interaction").contains(c.key))summary.put(c.label,named.queryForObject(sql+"select coalesce(sum(\""+c.key+"\"),0) from report_rows"+where,params,java.math.BigDecimal.class));
        List<Map<String,Object>> chart=List.of();
        if(!def.chart.isBlank()) {var key=cols.stream().filter(c->!c.numeric).findFirst();if(key.isPresent())chart=named.queryForList(sql+"select \""+key.get().key+"\" as label,sum(\""+def.chart+"\") as value from report_rows"+where+" group by 1 order by 2 desc limit 12",params);}
        return ResponseEntity.ok(Map.of("id",def.id,"title",def.title,"description",def.description,"columns",cols,"rows",rows,"total",total,"page",page,"size",size,"summary",summary,"chart",chart));
    }
    List<Map<String,Object>> normalize(List<Map<String,Object>> rows){for(var row:rows)row.replaceAll((k,v)->v instanceof Timestamp t?t.toLocalDateTime().toString():v);return rows;}
    static String escape(Object v){String s=v==null?"":v.toString();if(s.matches("^[=+@-].*"))s="'"+s;return "\""+s.replace("\"","\"\"")+"\"";}
}
