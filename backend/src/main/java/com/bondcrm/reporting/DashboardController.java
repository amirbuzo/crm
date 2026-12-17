package com.bondcrm.reporting;

import com.bondcrm.api.Catalog;
import org.springframework.web.bind.annotation.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.*;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.time.*;
import java.sql.Timestamp;
import java.util.*;
import static org.springframework.http.HttpStatus.BAD_REQUEST;
import static org.springframework.http.HttpStatus.FORBIDDEN;

@RestController @RequestMapping("/api")
public class DashboardController {
    final Catalog catalog;final JdbcTemplate jdbc;final NamedParameterJdbcTemplate named;
    public DashboardController(Catalog catalog,JdbcTemplate jdbc){this.catalog=catalog;this.jdbc=jdbc;this.named=new NamedParameterJdbcTemplate(jdbc);}
    final class Scope {
        final Map<String,Boolean> permissions=new HashMap<>();
        final MapSqlParameterSource params=new MapSqlParameterSource();final String cte;
        Scope(Authentication auth,int days,Integer clientId,Integer ownerId){
            var today=LocalDate.now();params.addValue("start",today.minusDays(days-1).atStartOfDay()).addValue("end",today.plusDays(1).atStartOfDay()).addValue("previous",today.minusDays(2L*days-1).atStartOfDay());
            for(var resource:catalog.resources)permissions.put(resource.name(),catalog.allowed(resource,auth));
            List<String> tables=new ArrayList<>();
            for(String table:List.of("clients","contactclients","contracts","requests","interactionservices","interactionlogs","assigns","potentialclients","potentialcontacts","events","company","claims","users","roles","eventlog")){
                var resource=catalog.resources.stream().filter(r->r.name().equals(table)).findFirst().orElseThrow();
                boolean permitted=catalog.allowed(resource,auth);permissions.put(table,permitted);
                String where=permitted?"true":"false";
                if(resource.columns().stream().anyMatch(c->c.name().equals("isactive")))where+=" and isactive=true";
                var ids=catalog.policy.recordIds(auth,table,"read");
                if(ids!=null){if(ids.isEmpty())where+=" and false";else {where+=" and id in (:ids_"+table+")";params.addValue("ids_"+table,ids);}}
                if(clientId!=null){params.addValue("clientFilter",clientId);where+=switch(table){case "clients"->" and id=:clientFilter";case "contactclients","contracts"->" and clientid=:clientFilter";case "requests","interactionservices"->" and clientcontactid in (select id from public.contactclients where clientid=:clientFilter)";case "interactionlogs","assigns"->" and interactionid in (select i.id from public.interactionservices i join public.contactclients cc on cc.id=i.clientcontactid where cc.clientid=:clientFilter)";default->"";};}
                if(ownerId!=null){params.addValue("ownerFilter",ownerId);where+=switch(table){case "clients"->" and useridassistent=:ownerFilter";case "contracts","contactclients"->" and clientid in(select id from public.clients where useridassistent=:ownerFilter)";case "interactionservices"->" and (usermodified=:ownerFilter or id in(select interactionid from public.assigns where userid=:ownerFilter and isactive=true))";case "requests","interactionlogs","assigns"->" and userid=:ownerFilter";case "potentialcontacts"->" and userassign=:ownerFilter";case "potentialclients"->" and (usercreated=:ownerFilter or id in(select potentialclient from public.potentialcontacts where userassign=:ownerFilter and isactive=true))";case "events"->" and (usercreated=:ownerFilter or contactid in(select id from public.potentialcontacts where userassign=:ownerFilter and isactive=true))";case "users"->" and id=:ownerFilter";case "eventlog"->" and (username=cast(:ownerFilter as text) or username in(select username from public.users where id=:ownerFilter))";default->"";};}
                tables.add(table+" as (select * from public."+table+" where "+where+")");
            }
            cte="with "+String.join(",",tables)+" ";
        }
        boolean can(String name){return permissions.getOrDefault(name,false);}
        long count(String sql){return named.queryForObject(cte+sql,params,Long.class);}
        List<Map<String,Object>> rows(String sql){var rows=named.queryForList(cte+sql,params);for(var row:rows)row.replaceAll((k,v)->v instanceof Timestamp t?t.toLocalDateTime().toString():v);return rows;}
    }
    Map<String,Object> kpi(String id,String label,Number value,String resource,String description,String tone){var card=new LinkedHashMap<String,Object>();card.put("id",id);card.put("label",label);card.put("value",value);card.put("resource",resource);card.put("description",description);card.put("tone",tone);return card;}
    Map<String,Object> windowKpi(Scope scope,String id,String label,String table,String date){
        long current=scope.count("select count(*) from "+table+" where "+date+">=:start and "+date+"<:end");
        long previous=scope.count("select count(*) from "+table+" where "+date+">=:previous and "+date+"<:start");
        var card=kpi(id,label,current,table,"In the selected period","green");card.put("previous",previous);card.put("change",previous==0?null:Math.round((current-previous)*1000.0/previous)/10.0);return card;
    }
    Map<String,Object> widget(String id,String title,String type,String resource,String description,List<Map<String,Object>> rows,String... fields){
        List<Map<String,String>> columns=new ArrayList<>();for(int i=0;i<fields.length;i+=2)columns.add(Map.of("key",fields[i],"label",fields[i+1]));
        return Map.of("id",id,"title",title,"type",type,"resource",resource,"description",description,"rows",rows,"columns",columns);
    }
    @GetMapping("/dashboard") @Transactional(readOnly=true,isolation=Isolation.REPEATABLE_READ)
    public Object dashboard(@RequestParam(defaultValue="90")int days,@RequestParam(required=false)Integer clientId,@RequestParam(required=false)Integer ownerId,Authentication auth){
        if(!Set.of(30,90,365).contains(days))throw new ResponseStatusException(BAD_REQUEST,"Choose 30, 90 or 365 days");
        var options=new Scope(auth,days,null,null);
        var clients=options.rows("select id,clientname as label from clients order by clientname limit 20");
        boolean hasOwners=options.can("clients")||options.can("interactionservices")||options.can("requests")||options.can("events")||options.can("potentialclients")||options.can("users");
        var owners=hasOwners?optionRows(options,"owners","",0,20).get("items"):List.<Map<String,Object>>of();
        if(clientId!=null){options.params.addValue("validateClient",clientId);if(options.count("select count(*) from clients where id=:validateClient")==0)throw new ResponseStatusException(BAD_REQUEST,"Client filter is unavailable");}
        if(ownerId!=null&&!hasOwner(options,ownerId))throw new ResponseStatusException(BAD_REQUEST,"Owner filter is unavailable");
        var scope=new Scope(auth,days,clientId,ownerId);var cards=new ArrayList<Map<String,Object>>();var widgets=new ArrayList<Map<String,Object>>();var actions=new ArrayList<Map<String,Object>>();
        boolean admin=catalog.policy.admin(auth);
        String workspace=admin?"administration":scope.can("requests")||scope.can("clients")?"service":scope.can("potentialclients")?"marketing":"general";
        if(scope.can("clients")){
            cards.add(kpi("clients","Active clients",scope.count("select count(*) from clients"),"clients","Current client portfolio","green"));
            cards.add(windowKpi(scope,"new_clients","New clients","clients","clientsincedate"));
            widgets.add(widget("client_growth","Client growth","trend","clients","New clients by month in the selected period",scope.rows("select to_char(clientsincedate,'YYYY-MM') as label,count(*) as value from clients where clientsincedate>=:start and clientsincedate<:end group by 1 order by 1")));
        }
        if(scope.can("contracts")){
            cards.add(kpi("contracts","Live contracts",scope.count("select count(*) from contracts where status=0 and datestarted<=current_timestamp and datefinished>=current_timestamp"),"contracts","Started, active and not expired","green"));
            cards.add(kpi("renewals","Renewals in 30 days",scope.count("select count(*) from contracts where status=0 and datefinished>=current_timestamp and datefinished<current_timestamp+interval '30 days'"),"contracts","Upcoming expiry dates","amber"));
            widgets.add(widget("contract_value","Contract portfolio","table","contracts","Live contract value, kept separate by currency",scope.rows("select cu.code as currency,count(ct.id) as contracts,sum(ct.contractvalue) as value from contracts ct join public.currency cu on cu.id=ct.currency where ct.status=0 and ct.datestarted<=current_timestamp and ct.datefinished>=current_timestamp group by cu.code order by cu.code"),"currency","Currency","contracts","Contracts","value","Contract value"));
            widgets.add(widget("renewals","Upcoming renewals","table","contracts","Contracts expiring in the next 90 days",scope.rows("select ct.id,coalesce(c.clientname,'Customer') as client,ct.datefinished as expires,ct.contractvalue as value,cu.code as currency from contracts ct left join clients c on c.id=ct.clientid left join public.currency cu on cu.id=ct.currency where ct.status=0 and ct.datefinished>=current_timestamp and ct.datefinished<current_timestamp+interval '90 days' order by ct.datefinished limit 6"),"client","Client","expires","Expires","value","Value","currency","Currency"));
        }
        if(scope.can("requests")){
            cards.add(kpi("open_requests","Open requests",scope.count("select count(*) from requests where status not in (1,2)"),"requests","In progress or under review","amber"));
            widgets.add(widget("request_status","Request status","bars","requests","Current request workload",scope.rows("select case status when 0 then 'In progress' when 1 then 'Completed' when 2 then 'Closed' when 3 then 'Under review' else 'Other' end as label,count(*) as value from requests group by status order by status")));
            widgets.add(widget("request_queue","Recent open requests","table","requests","Open requests, newest first",scope.rows("select r.id,r.description as request,coalesce(c.clientname,'Customer') as client,p.priorityname as priority,r.createddate as opened from requests r left join contactclients cc on cc.id=r.clientcontactid left join clients c on c.id=cc.clientid left join public.priorities p on p.id=r.priority where r.status not in (1,2) order by r.createddate desc,r.id desc limit 6"),"request","Request","client","Client","priority","Priority","opened","Opened"));
        }
        if(scope.can("claims"))cards.add(kpi("claim_categories","Claim categories",scope.count("select count(*) from claims"),"claims","Configured service classifications","neutral"));
        if(scope.can("interactionservices")){
            cards.add(kpi("open_services","Open services",scope.count("select count(*) from interactionservices where status<>2"),"interactionservices","Service work not marked finished","blue"));
            cards.add(windowKpi(scope,"service_activity","Service activity","interactionservices","datestarted"));
            widgets.add(widget("service_trend","Service activity","trend","interactionservices","Interactions started by month",scope.rows("select to_char(datestarted,'YYYY-MM') as label,count(*) as value from interactionservices where datestarted>=:start and datestarted<:end group by 1 order by 1")));
            widgets.add(widget("upcoming_work","Upcoming service work","table","interactionservices","Scheduled interactions over the next 30 days",scope.rows("select i.id,i.userdescription as title,i.datestarted as starts,i.period as hours from interactionservices i where i.datestarted>=current_timestamp and i.datestarted<current_timestamp+interval '30 days' and i.status<>2 order by i.datestarted limit 6"),"title","Service","starts","Starts","hours","Hours"));
        }
        if(scope.can("potentialclients")){
            cards.add(kpi("prospects","Active prospects",scope.count("select count(*) from potentialclients"),"potentialclients","Current marketing portfolio","green"));
            cards.add(kpi("qualified_prospects","Mature prospects",scope.count("select count(*) from potentialclients where status=2"),"potentialclients","Prospects marked mature in the CRM","blue"));
            cards.add(windowKpi(scope,"new_prospects","New prospects","potentialclients","createddate"));
            widgets.add(widget("prospect_stages","Prospect stages","bars","potentialclients","Existing CRM status codes, rather than inferred sales conversions",scope.rows("select case status when 0 then 'Unknown' when 1 then 'Early stage' when 2 then 'Mature' else 'Other' end as label,count(*) as value from potentialclients group by status order by status")));
            widgets.add(widget("lead_growth","Prospect growth","trend","potentialclients","New prospects by month in the selected period",scope.rows("select to_char(createddate,'YYYY-MM') as label,count(*) as value from potentialclients where createddate>=:start and createddate<:end group by 1 order by 1")));
        }
        if(scope.can("potentialcontacts"))cards.add(kpi("marketing_contacts","Marketing contacts",scope.count("select count(*) from potentialcontacts"),"potentialcontacts","People in the prospect network","neutral"));
        if(scope.can("events")){
            cards.add(kpi("followups_due","Follow-ups due",scope.count("select count(*) from events where recontact=true and recontactdate<=current_timestamp"),"events","Active follow-ups past their planned date","amber"));
            cards.add(windowKpi(scope,"marketing_activity","Contact activity","events","contactdate"));
            widgets.add(widget("marketing_channels","Contact channels","bars","events","Contact activity within the selected period",scope.rows("select contactway as label,count(*) as value from events where contactdate>=:start and contactdate<:end group by contactway order by count(*) desc")));
            widgets.add(widget("marketing_followups","Follow-up agenda","table","events","Active follow-ups due or planned within the next 30 days",scope.rows("select e.id,e.information as activity,coalesce(pc.name||' '||pc.surname,'Contact') as contact,e.recontactdate as due from events e left join potentialcontacts pc on pc.id=e.contactid where e.recontact=true and e.recontactdate<current_timestamp+interval '30 days' order by e.recontactdate limit 8"),"activity","Activity","contact","Contact","due","Follow-up"));
        }
        if(admin){
            cards.add(kpi("users","Active users",scope.count("select count(*) from users"),"users","Accounts currently enabled","neutral"));
            cards.add(kpi("audit_today","Changes today",scope.count("select count(*) from eventlog where log_timestamp>=current_date"),"eventlog","Recorded create, update and deactivate actions","blue"));
            widgets.add(widget("team_workload","Staff workload","table","users","Active assignments by enabled user",scope.rows("select u.id,u.name||' '||u.surname as person,u.username,count(a.id) filter(where i.id is not null) as assignments,count(a.id) filter(where i.datefinished<current_timestamp and i.status<>2) as overdue from users u left join assigns a on a.userid=u.id left join interactionservices i on i.id=a.interactionid group by u.id,u.name,u.surname,u.username order by count(a.id) desc,u.username limit 8"),"person","Staff member","username","Username","assignments","Assignments","overdue","Overdue"));
            widgets.add(widget("administration","Administration","health","users","Configuration and access overview",List.of(Map.of("label","Enabled users","value",scope.count("select count(*) from users"),"resource","users"),Map.of("label","Active roles","value",scope.count("select count(*) from roles"),"resource","roles"),Map.of("label","Claim categories","value",scope.count("select count(*) from claims"),"resource","claims"))));
            widgets.add(widget("recent_activity","Recent changes","activity","eventlog","Latest persisted CRM audit entries",scope.rows("select e.id,coalesce(u.name||' '||u.surname,e.username) as person,e.action,e.objecttype as resource,e.objectid as record_id,e.log_timestamp as time from eventlog e left join users u on cast(u.id as text)=e.username order by e.log_timestamp desc,e.id desc limit 8"),"person","Person","action","Action","resource","Module","time","Time"));
        }
        for(var resource:catalog.resources)if(scope.can(resource.name())&&!resource.readonly()&&catalog.policy.allowed(auth,resource.name(),resource.domain(),"write")){
            if(Set.of("clients","company","contracts","requests","interactionservices","potentialclients","potentialcontacts","events","users","roles","claims","dynamicfield","currency","userpermission").contains(resource.name()))actions.add(Map.of("label",resource.label(),"resource",resource.name(),"create",true));
        }
        var user=jdbc.queryForMap("select name,surname,username from public.users where id=?",Integer.valueOf(auth.getName()));
        return Map.of("workspace",workspace,"user",Map.of("name",user.get("name")+" "+user.get("surname"),"username",user.get("username")),"days",days,"generatedAt",LocalDateTime.now().toString(),"kpis",cards,"widgets",widgets,"actions",actions,"filters",Map.of("clients",clients,"owners",owners));
    }

    private static final String OWNER_OPTIONS="select distinct u.id,concat_ws(' ',u.name,u.surname) as label from public.users u where u.isactive=true and u.id in (select useridassistent from clients where useridassistent is not null union select usermodified from contracts where usermodified is not null union select usercreated from contracts where usercreated is not null union select usermodified from interactionservices where usermodified is not null union select userid from assigns where userid is not null union select userid from requests where userid is not null union select userassign from potentialcontacts where userassign is not null union select usercreated from potentialclients where usercreated is not null union select usercreated from events where usercreated is not null union select usermodified from events where usermodified is not null union select userid from interactionlogs where userid is not null)";
    private boolean hasOwner(Scope scope,int ownerId){scope.params.addValue("ownerCheck",ownerId);return scope.count("select count(*) from ("+OWNER_OPTIONS+" and u.id=:ownerCheck) candidates")>0;}
    private Map<String,Object> optionRows(Scope scope,String type,String q,int page,int size){
        if(page<0||page>100000||size<1||size>50)throw new ResponseStatusException(BAD_REQUEST,"Invalid option pagination");if(q.length()>200)throw new ResponseStatusException(BAD_REQUEST,"Search text is too long");
        String search="%"+q.toLowerCase(Locale.ROOT).replace("\\","\\\\").replace("%","\\%").replace("_","\\_")+"%";scope.params.addValue("optionSearch",search).addValue("optionLimit",size).addValue("optionOffset",(long)page*size);
        String source;
        if(type.equals("clients")){if(!scope.can("clients"))throw new ResponseStatusException(FORBIDDEN,"Client filter is unavailable");source="select id,clientname as label from clients where lower(clientname) like :optionSearch";}
        else if(type.equals("owners")){boolean allowed=scope.can("clients")||scope.can("interactionservices")||scope.can("requests")||scope.can("events")||scope.can("potentialclients")||scope.can("users");if(!allowed)throw new ResponseStatusException(FORBIDDEN,"Owner filter is unavailable");source=OWNER_OPTIONS+" and lower(concat_ws(' ',u.name,u.surname)) like :optionSearch";}
        else throw new ResponseStatusException(BAD_REQUEST,"Unknown dashboard filter");
        long total=scope.count("select count(*) from ("+source+") options");var items=scope.rows("select * from ("+source+") options order by label,id limit :optionLimit offset :optionOffset");return Map.of("items",items,"total",total,"page",page,"size",size,"totalPages",(total+size-1)/size,"hasNext",(long)(page+1)*size<total,"hasPrevious",page>0);
    }
    @GetMapping("/dashboard/options") @Transactional(readOnly=true)
    public Object options(@RequestParam String type,@RequestParam(defaultValue="")String q,@RequestParam(defaultValue="0")int page,@RequestParam(defaultValue="20")int size,Authentication auth){return optionRows(new Scope(auth,90,null,null),type,q,page,size);}
}
