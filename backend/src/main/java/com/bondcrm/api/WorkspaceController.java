package com.bondcrm.api;
import org.springframework.web.bind.annotation.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import java.time.*;
import java.util.*;
import static org.springframework.http.HttpStatus.*;
@RestController @RequestMapping("/api")
public class WorkspaceController {
    final JdbcTemplate jdbc;final Catalog catalog;
    public WorkspaceController(JdbcTemplate jdbc,Catalog catalog){this.jdbc=jdbc;this.catalog=catalog;}
    int id(Authentication a){return Integer.parseInt(a.getName());}
    @GetMapping("/profile") public Object profile(Authentication a){return jdbc.queryForMap("select id,name,surname,username,email,phone,mobile,address,language,theme,currency,dateformat,birthday,gender,version from users where id=?",id(a));}
    @PutMapping("/profile") @Transactional public Object profile(@RequestBody Map<String,Object> body,Authentication a){
        Set<String> allowed=Set.of("name","surname","email","phone","mobile","address","language","theme","currency","dateformat");
        if(!body.containsKey("version"))throw new ResponseStatusException(BAD_REQUEST,"Version required");
        if(body.containsKey("language")&&!Set.of("en","sq").contains(body.get("language")))throw new ResponseStatusException(BAD_REQUEST,"Supported languages: en, sq");
        List<Object> values=new ArrayList<>();List<String> fields=new ArrayList<>();
        for(var entry:body.entrySet()){if(entry.getKey().equals("version"))continue;if(!allowed.contains(entry.getKey()))throw new ResponseStatusException(BAD_REQUEST,"Unknown profile field");String v=entry.getValue()==null?"":entry.getValue().toString();if(v.length()>50&& !entry.getKey().equals("email"))throw new ResponseStatusException(BAD_REQUEST,"Profile field too long");if(v.length()>100)throw new ResponseStatusException(BAD_REQUEST,"Profile field too long");fields.add(entry.getKey()+"=?");values.add(v);}
        if(fields.isEmpty())return profile(a);values.add(id(a));values.add(body.get("version"));
        if(jdbc.update("update users set "+String.join(",",fields)+",modifieddate=current_timestamp,version=version+1 where id=? and version=?",values.toArray())!=1)throw new ResponseStatusException(CONFLICT,"Profile changed; reload");return profile(a);
    }
    @PostMapping("/profile/password") @Transactional public Object password(@RequestBody Map<String,String> body,Authentication a){
        var encoder=new BCryptPasswordEncoder();String current=body.get("currentPassword"),next=body.get("newPassword");
        if(current==null||next==null||next.length()<10||next.length()>72)throw new ResponseStatusException(BAD_REQUEST,"New password must contain 10 to 72 characters");
        if(!encoder.matches(current,jdbc.queryForObject("select userpass from users where id=?",String.class,id(a))))throw new ResponseStatusException(BAD_REQUEST,"Current password is incorrect");
        jdbc.update("update users set userpass=?,tokenversion=tokenversion+1,version=version+1,modifieddate=current_timestamp where id=?",encoder.encode(next),id(a));return Map.of("message","Password changed; sign in again");
    }
    @GetMapping("/dynamic-fields/{resource}") public Object fields(@PathVariable String resource,Authentication a){catalog.require(resource,a);var rows=jdbc.queryForList("select fieldkey,label,length,required,requiredmessage,type,mask,regex,attributes from dynamicfield where isactive=true and lower(entitytype)=? order by id",resource);for(var row:rows)if(row.get("attributes")!=null)try{row.put("attributes",new com.fasterxml.jackson.databind.ObjectMapper().readValue(row.get("attributes").toString(),Map.class));}catch(Exception ex){row.put("attributes",Map.of());}return rows;}
    @GetMapping("/lookups") @Transactional(readOnly=true)
    public Object allLookups(Authentication a){
        var result=new LinkedHashMap<String,Object>();
        for(String resource:List.of("aims","claims","interactioncategories","interactionservicetypes","priorities","states","currency","users","roles","cities","bussinesstypes","contracttypes","eventcategories","potentialcontactcategories")){
            catalog.resources.stream().filter(r->r.name().equals(resource)&&catalog.allowed(r,a)).findFirst()
                .ifPresent(r->result.put(resource,lookupRows(r,a)));
        }
        return result;
    }
    @GetMapping("/lookups/{resource}") @Transactional(readOnly=true)
    public Object lookups(@PathVariable String resource,@RequestParam(required=false) String source,Authentication a){
        if(source!=null&&!source.isBlank()){
            var parent=catalog.require(source,a);
            if(parent.columns().stream().noneMatch(f->resource.equals(f.reference())))throw new ResponseStatusException(FORBIDDEN,"Not a referenced resource");
        }
        var target=catalog.resources.stream().filter(r->r.name().equals(resource)).findFirst().orElseThrow(()->new ResponseStatusException(NOT_FOUND,"Unknown reference"));
        if(source==null||source.isBlank())catalog.require(resource,a);
        return lookupRows(target,a);
    }
    private List<Map<String,Object>> lookupRows(Catalog.Resource target,Authentication a){
        String resource=target.name();var names=target.columns().stream().map(Catalog.Field::name).toList();
        String label;
        if(resource.equals("users"))label="coalesce(nullif(concat_ws(' ',nullif(name,''),nullif(surname,'')),''),nullif(username,''),'User')";
        else if(resource.equals("contactclients"))label="coalesce(nullif(concat_ws(' — ',nullif(c.clientname,''),nullif(concat_ws(' ',nullif(cc.name,''),nullif(cc.surname,'')),'')),''),'Contact')";
        else if(resource.equals("potentialcontacts"))label="coalesce(nullif(concat_ws(' ',nullif(name,''),nullif(surname,'')),''),'Prospect contact')";
        else {
            String column=List.of("clientname","name","description","priorityname","bussinesstype","aimdescription","claimdescription","code","username").stream().filter(names::contains).findFirst().orElseThrow(()->new ResponseStatusException(BAD_REQUEST,"Reference entity has no display name"));
            label="coalesce(nullif(cast(\""+column+"\" as text),''),'Unnamed')";
        }
        String sql=resource.equals("contactclients")?"select cc.id,cc.clientid,"+label+" as label from contactclients cc left join clients c on c.id=cc.clientid"+(names.contains("isactive")?" where cc.isactive=true":"")+" order by c.clientname,cc.name,cc.surname":"select id,"+label+" as label from \""+resource+"\""+(names.contains("isactive")?" where isactive=true":"")+" order by id";
        var rows=jdbc.queryForList(sql);var ids=catalog.policy.recordIds(a,resource,"read");
        if(ids!=null)rows.removeIf(r->!ids.contains(((Number)r.get("id")).intValue()));
        return rows;
    }
    @GetMapping("/schedule") public Object schedule(@RequestParam LocalDate from,@RequestParam LocalDate to,Authentication a){
        if(to.isBefore(from)||to.isAfter(from.plusYears(1)))throw new ResponseStatusException(BAD_REQUEST,"Choose a schedule window of at most one year");
        List<Map<String,Object>> rows=new ArrayList<>();
        if(catalog.allowed(catalog.resources.stream().filter(r->r.name().equals("interactionservices")).findFirst().orElseThrow(),a))rows.addAll(jdbc.queryForList("select i.id,i.userdescription as title,i.datestarted as start,i.datefinished as finish,'interactionservices' as resource from interactionservices i where i.isactive=true and i.datestarted<? and i.datefinished>=? and (? or i.usermodified=? or exists(select 1 from assigns a where a.interactionid=i.id and a.userid=? and a.isactive=true)) order by i.datestarted",to.plusDays(1).atStartOfDay(),from.atStartOfDay(),catalog.policy.admin(a),id(a),id(a)));
        if(catalog.allowed(catalog.resources.stream().filter(r->r.name().equals("events")).findFirst().orElseThrow(),a))rows.addAll(jdbc.queryForList("select id,information as title,contactdate as start,contactdate as finish,'events' as resource from events where isactive=true and contactdate>=? and contactdate<? and (? or usercreated=? or exists(select 1 from potentialcontacts pc where pc.id=events.contactid and pc.userassign=?))",from.atStartOfDay(),to.plusDays(1).atStartOfDay(),catalog.policy.admin(a),id(a),id(a)));
        rows.removeIf(r->{var ids=catalog.policy.recordIds(a,r.get("resource").toString(),"read");return ids!=null&&!ids.contains(((Number)r.get("id")).intValue());});
        for(var r:rows)r.replaceAll((k,v)->v instanceof java.sql.Timestamp t?t.toLocalDateTime().toString():v);return rows;
    }
    @GetMapping("/tasks") public Object tasks(Authentication a){catalog.require("assigns",a);var rows=jdbc.queryForList("select a.id,i.id as interactionid,i.userdescription as title,i.datestarted,i.datefinished,i.status from assigns a join interactionservices i on i.id=a.interactionid where a.userid=? and a.isactive=true and i.isactive=true order by i.datestarted",id(a));rows.removeIf(r->{var ids=catalog.policy.recordIds(a,"interactionservices","read");return ids!=null&&!ids.contains(((Number)r.get("interactionid")).intValue());});return rows;}
}
