package com.bondcrm.api;

import com.bondcrm.model.InteractionservicesRecord;
import org.springframework.web.bind.annotation.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.*;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import java.time.*;
import java.sql.Timestamp;
import java.util.*;
import static org.springframework.http.HttpStatus.*;

@RestController @RequestMapping("/api/interactions")
public class InteractionWorkspaceController {
    final Catalog catalog;final RecordService records;final JdbcTemplate jdbc;final NamedParameterJdbcTemplate named;
    public InteractionWorkspaceController(Catalog catalog,RecordService records,JdbcTemplate jdbc){this.catalog=catalog;this.records=records;this.jdbc=jdbc;this.named=new NamedParameterJdbcTemplate(jdbc);}
    final class Scope {
        final MapSqlParameterSource params=new MapSqlParameterSource();final String cte;
        Scope(Authentication auth){
            List<String> clauses=new ArrayList<>();
            for(String table:List.of("interactionservices","interactionlogs","clients","contactclients","contracts","assigns")){
                var resource=catalog.resources.stream().filter(r->r.name().equals(table)).findFirst().orElseThrow();boolean allowed=catalog.allowed(resource,auth);
                String where=allowed?"isactive=true":"false";var ids=catalog.policy.recordIds(auth,table,"read");
                if(ids!=null){if(ids.isEmpty())where+=" and false";else{where+=" and id in (:ids_"+table+")";params.addValue("ids_"+table,ids);}}
                clauses.add(table+" as (select * from public."+table+" where "+where+")");
            }
            cte="with "+String.join(",",clauses)+" ";
        }
        List<Map<String,Object>> rows(String query){var rows=named.queryForList(cte+query,params);for(var row:rows)row.replaceAll((k,v)->v instanceof Timestamp t?t.toLocalDateTime().toString():v);return rows;}
        long count(String query){return named.queryForObject(cte+query,params,Long.class);}
    }
    InteractionservicesRecord require(int id,Authentication auth){var resource=catalog.require("interactionservices",auth);catalog.policy.record(auth,resource.name(),id,"read");var interaction=(InteractionservicesRecord)records.get(resource,id);if(!Boolean.TRUE.equals(interaction.isactive))throw new ResponseStatusException(NOT_FOUND,"Interaction is inactive");return interaction;}
    static final String SELECT="""
      select i.id,i.version,i.userdescription as title,i.status,i.priority,i.datestarted as starts,i.datefinished as finishes,
        i.period as planned_hours,i.price,i.othercost as other_cost,i.contract as contract_covered,
        c.clientname as client,c.id as client_id,cc.name||' '||cc.surname as contact,
        p.priorityname as priority_label,a.aimdescription as aim,cat.description as category,cu.code as currency,
        (select count(*) from interactionlogs l where l.interactionid=i.id) as log_count,
        (select coalesce(sum(l.timeperiod),0) from interactionlogs l where l.interactionid=i.id) as logged_hours
      from interactionservices i left join contactclients cc on cc.id=i.clientcontactid left join clients c on c.id=cc.clientid
      left join public.priorities p on p.id=i.priority left join public.aims a on a.id=i.aimid
      left join public.interactioncategories cat on cat.id=i.categoryid left join public.currency cu on cu.id=i.currency
      """;
    @GetMapping @Transactional(readOnly=true)
    public Object list(@RequestParam(defaultValue="0")int page,@RequestParam(defaultValue="12")int size,@RequestParam(defaultValue="")String q,
      @RequestParam(required=false)Integer status,@RequestParam(required=false)Integer priority,@RequestParam(required=false)Integer clientId,@RequestParam(required=false)Integer ownerId,
      @RequestParam(required=false)LocalDate from,@RequestParam(required=false)LocalDate to,Authentication auth){
        catalog.require("interactionservices",auth);if(page<0||size<1||size>100)throw new ResponseStatusException(BAD_REQUEST,"Invalid pagination");
        if(from!=null&&to!=null&&to.isBefore(from))throw new ResponseStatusException(BAD_REQUEST,"Invalid date range");
        var scope=new Scope(auth);String where=" where true";
        if(!q.isBlank()){scope.params.addValue("q","%"+q.toLowerCase(Locale.ROOT).replace("\\","\\\\").replace("%","\\%").replace("_","\\_")+"%");where+=" and (lower(i.userdescription) like :q or lower(coalesce(c.clientname,'')) like :q)";}
        if(status!=null){where+=" and i.status=:status";scope.params.addValue("status",status);}
        if(priority!=null){where+=" and i.priority=:priority";scope.params.addValue("priority",priority);}
        if(clientId!=null){where+=" and c.id=:client";scope.params.addValue("client",clientId);}
        if(ownerId!=null){where+=" and (i.usermodified=:owner or exists(select 1 from assigns x where x.interactionid=i.id and x.userid=:owner))";scope.params.addValue("owner",ownerId);}
        if(from!=null){where+=" and i.datestarted>=:from";scope.params.addValue("from",from.atStartOfDay());}
        if(to!=null){where+=" and i.datestarted<:to";scope.params.addValue("to",to.plusDays(1).atStartOfDay());}
        String base=" from interactionservices i left join contactclients cc on cc.id=i.clientcontactid left join clients c on c.id=cc.clientid"+where;
        long total=scope.count("select count(*)"+base);var summary=scope.rows("select count(*) as total,count(*) filter(where i.status<>2) as open,count(*) filter(where i.status=2) as finished,count(*) filter(where i.datefinished<current_timestamp and i.status<>2) as overdue"+base).get(0);
        scope.params.addValue("limit",size).addValue("offset",(long)page*size);
        var items=scope.rows(SELECT+where+" order by case when i.status=2 then 1 else 0 end,i.datestarted desc,i.id desc limit :limit offset :offset");
        return Map.of("items",items,"total",total,"page",page,"size",size,"summary",summary,"clients",scope.rows("select id,clientname as label from clients order by clientname"),"priorities",jdbc.queryForList("select id,priorityname as label from priorities where isactive=true order by id"),"canCreate",catalog.policy.allowed(auth,"interactionservices","service","write"));
    }
    @GetMapping("/{id}") @Transactional(readOnly=true)
    public Object detail(@PathVariable int id,Authentication auth){
        var interaction=require(id,auth);var scope=new Scope(auth);scope.params.addValue("id",id);var context=scope.rows(SELECT+" where i.id=:id").get(0);
        var logResource=catalog.resources.stream().filter(r->r.name().equals("interactionlogs")).findFirst().orElseThrow();var writeIds=catalog.policy.recordIds(auth,"interactionservices","write");
        var contractResource=catalog.resources.stream().filter(r->r.name().equals("contracts")).findFirst().orElseThrow();boolean canReadContracts=catalog.allowed(contractResource,auth);
        boolean canWrite=catalog.policy.allowed(auth,"interactionservices","service","write")&&(writeIds==null||writeIds.contains(id));
        boolean canLog=catalog.allowed(logResource,auth)&&catalog.policy.allowed(auth,"interactionlogs","service","write");
        Integer clientId=context.get("client_id") instanceof Number n?n.intValue():null;
        Map<String,Object> clientInfo=Map.of();List<Map<String,Object>> contracts=List.of();List<Map<String,Object>> recentServices=List.of();
        if(clientId!=null){
            scope.params.addValue("client_id",clientId).addValue("contact_id",interaction.clientcontactid);
            var clientRows=scope.rows("select c.id,c.clientname,case c.legalstatus when '0' then 'SHA' when '1' then 'SHPK' when '2' then 'PF' else nullif(c.legalstatus,'') end as legal_status,bt.bussinesstype as business_type,p.priorityname as priority,c.phone,c.mobilephone,c.administrator,c.nipt,c.clientsincedate,c.fax,c.address,c.email,c.website,city.description as city,c.numberofemployee,case c.status when 3 then 'Matured' when 4 then 'Beginner' when null then null else 'Unmapped legacy status ('||c.status||')' end as client_status,coalesce(u.name||' '||u.surname,u.username) as assistant,cc.name as contact_name,cc.surname as contact_surname,cc.mobilephone as contact_mobile,cc.email as contact_email,cc.officenumber as contact_phone from clients c left join contactclients cc on cc.id=:contact_id and cc.clientid=c.id left join public.bussinesstypes bt on bt.id=c.bussinesstype left join public.priorities p on p.id=c.priority left join public.cities city on city.id=c.city left join public.users u on u.id=c.useridassistent where c.id=:client_id");
            if(!clientRows.isEmpty())clientInfo=clientRows.get(0);
            contracts=scope.rows("select ct.id,ct.datestarted,ct.datefinished,ct.contractdate,ct.status,ct.contractvalue,ct.exchangerate,ct.information,ctyp.description as contract_type,cu.code as currency from contracts ct left join public.contracttypes ctyp on ctyp.id=ct.type left join public.currency cu on cu.id=ct.currency where ct.clientid=:client_id order by ct.datefinished desc,ct.id desc limit 6");
            recentServices=scope.rows(SELECT+" where c.id=:client_id order by i.datestarted desc,i.id desc limit 3");
        }
        return Map.of("interaction",interaction,"context",context,"clientInfo",clientInfo,"contracts",contracts,"recentServices",recentServices,"assignees",scope.rows("select x.id,u.name||' '||u.surname as name from assigns x join public.users u on u.id=x.userid and u.isactive=true where x.interactionid=:id order by u.name"),"canReadContracts",canReadContracts,"canWrite",canWrite,"canLog",canLog,"canReadLogs",catalog.allowed(logResource,auth));
    }
    @GetMapping("/{id}/logs") @Transactional(readOnly=true)
    public Object logs(@PathVariable int id,@RequestParam(defaultValue="0")int page,@RequestParam(defaultValue="20")int size,Authentication auth){
        require(id,auth);catalog.require("interactionlogs",auth);if(page<0||size<1||size>100)throw new ResponseStatusException(BAD_REQUEST,"Invalid pagination");
        var scope=new Scope(auth);scope.params.addValue("id",id).addValue("limit",size).addValue("offset",(long)page*size);
        var summary=scope.rows("select count(*) as total,coalesce(sum(timeperiod),0) as hours from interactionlogs where interactionid=:id").get(0);
        return Map.of("items",scope.rows("select l.id,l.note,l.timeperiod as hours,l.interactionstatus as status,l.createddate as created,u.name||' '||u.surname as author,t.description as type from interactionlogs l left join public.users u on u.id=l.userid left join public.interactionservicetypes t on t.id=l.interactiontype where l.interactionid=:id order by l.createddate desc,l.id desc limit :limit offset :offset"),"total",summary.get("total"),"hours",summary.get("hours"),"page",page,"size",size);
    }
    public record WorkLog(String note,Double hours,Integer typeId,Integer status){}
    @PostMapping("/{id}/logs") @ResponseStatus(HttpStatus.CREATED) @Transactional
    public Object addLog(@PathVariable int id,@RequestBody WorkLog draft,Authentication auth){
        var interaction=require(id,auth);var resource=catalog.require("interactionlogs",auth);catalog.policy.require(auth,resource.name(),resource.domain(),"write");
        if(draft.note==null||draft.note.isBlank()||draft.note.length()>10000||draft.hours==null||!Double.isFinite(draft.hours)||draft.hours<0||draft.hours>24||draft.typeId==null||draft.status!=null&&!Set.of(0,1,2,3).contains(draft.status))throw new ResponseStatusException(BAD_REQUEST,"Provide a note, a valid type and 0–24 hours");
        if(jdbc.queryForObject("select count(*) from interactionservicetypes where id=? and isactive=true",Integer.class,draft.typeId)==0)throw new ResponseStatusException(BAD_REQUEST,"Unknown work log type");
        return records.save(resource,null,Map.of("interactionid",id,"userid",Integer.parseInt(auth.getName()),"note",draft.note.trim(),"interactionstatus",draft.status==null?0:draft.status,"timeperiod",draft.hours,"interactiontype",draft.typeId,"type",draft.typeId,"contactid",interaction.clientcontactid),auth);
    }
    public record StatusChange(Integer status,Long version){}
    @PutMapping("/{id}/status") @Transactional
    public Object status(@PathVariable int id,@RequestBody StatusChange change,Authentication auth){require(id,auth);if(change.status==null||change.version==null||!Set.of(0,1,2,4,5).contains(change.status))throw new ResponseStatusException(BAD_REQUEST,"Invalid status or missing version");return records.save(catalog.require("interactionservices",auth),id,Map.of("status",change.status,"version",change.version),auth);}
}
