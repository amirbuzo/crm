package com.bondcrm.api;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.context.ApplicationContext;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.domain.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.server.ResponseStatusException;
import jakarta.persistence.criteria.Predicate;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import static org.springframework.http.HttpStatus.*;

@Service @SuppressWarnings({"rawtypes","unchecked"})
public class RecordService {
    final Catalog catalog; final ApplicationContext context; final ObjectMapper mapper;
    public RecordService(Catalog catalog,ApplicationContext context,ObjectMapper mapper) {this.catalog=catalog;this.context=context;this.mapper=mapper;}
    JpaRepository repo(Catalog.Resource r) { return (JpaRepository)context.getBean(r.name()+"RecordRepository"); }
    Class<?> type(Catalog.Resource r) {try{return Class.forName("com.bondcrm.model."+Character.toUpperCase(r.name().charAt(0))+r.name().substring(1)+"Record");}catch(Exception e){throw new IllegalStateException(e);}}
    Object value(Object o,String f) {try{return o.getClass().getField(f).get(o);}catch(Exception e){return null;}}
    void set(Object o,String f,Object value) {try{var field=o.getClass().getField(f);field.set(o,mapper.convertValue(value,field.getType()));}catch(NoSuchFieldException ignored){}catch(Exception e){throw new ResponseStatusException(BAD_REQUEST,"Invalid value for "+f);}}
    @Transactional(readOnly=true)
    public Object list(Catalog.Resource r,String q,int page,int size,boolean active,String sort,String direction,Integer clientId,Integer contactId,Integer interactionId,Integer potentialClientId,Integer potentialContactId,Map<String,String> params,Authentication auth) {
        if(page<0||page>100000||size<1||size>100) throw new ResponseStatusException(BAD_REQUEST,"Invalid pagination");
        if(q!=null&&q.length()>256)throw new ResponseStatusException(BAD_REQUEST,"Search text is too long");
        if(!Set.of("asc","desc").contains(direction.toLowerCase(Locale.ROOT)))throw new ResponseStatusException(BAD_REQUEST,"Invalid sort direction");
        boolean sortable=sort.equals("id")||r.columns().stream().anyMatch(c->c.name().equals(sort));
        if(!sortable||Set.of("userpass","attributes").contains(sort))throw new ResponseStatusException(BAD_REQUEST,"Unknown sort field");
        Map<String,String> filters=new LinkedHashMap<>(),containsFilters=new LinkedHashMap<>();
        for(var entry:params.entrySet())if(entry.getKey().startsWith("filter.")||entry.getKey().startsWith("contains.")){boolean contains=entry.getKey().startsWith("contains.");String name=entry.getKey().substring(contains?9:7);var field=r.columns().stream().filter(c->c.name().equals(name)).findFirst().orElse(null);if(name.isBlank()||field==null||Set.of("userpass","attributes").contains(name))throw new ResponseStatusException(BAD_REQUEST,"Unknown filter field");if(contains&&!field.type().startsWith("varchar")&&!field.type().equals("text"))throw new ResponseStatusException(BAD_REQUEST,"Contains search requires a text field");if(entry.getValue()!=null&&!entry.getValue().isBlank()){if(entry.getValue().length()>512)throw new ResponseStatusException(BAD_REQUEST,"Filter value is too long");(contains?containsFilters:filters).put(name,entry.getValue());}}
        Set<String> reserved=Set.of("q","page","size","active","sort","direction","clientId","contactId","interactionId","potentialClientId","potentialContactId");
        for(String key:params.keySet())if(!reserved.contains(key)&&!key.startsWith("filter.")&&!key.startsWith("contains."))throw new ResponseStatusException(BAD_REQUEST,"Unknown query parameter");
        if(clientId!=null){catalog.require("clients",auth);catalog.policy.record(auth,"clients",clientId,"read");if(!Set.of("contactclients","contracts","interactionservices","requests","interactionlogs").contains(r.name()))throw new ResponseStatusException(BAD_REQUEST,"Client relationship filter is not supported for this resource");}
        if(contactId!=null){catalog.require("contactclients",auth);catalog.policy.record(auth,"contactclients",contactId,"read");if(!Set.of("interactionservices","requests").contains(r.name()))throw new ResponseStatusException(BAD_REQUEST,"Contact relationship filter is not supported for this resource");}
        if(interactionId!=null){catalog.require("interactionservices",auth);catalog.policy.record(auth,"interactionservices",interactionId,"read");if(!r.name().equals("interactionlogs"))throw new ResponseStatusException(BAD_REQUEST,"Interaction relationship filter is not supported for this resource");}
        if(potentialClientId!=null){catalog.require("potentialclients",auth);catalog.policy.record(auth,"potentialclients",potentialClientId,"read");if(!r.name().equals("potentialcontacts"))throw new ResponseStatusException(BAD_REQUEST,"Prospect relationship filter is not supported for this resource");}
        if(potentialContactId!=null){catalog.require("potentialcontacts",auth);catalog.policy.record(auth,"potentialcontacts",potentialContactId,"read");if(!r.name().equals("events"))throw new ResponseStatusException(BAD_REQUEST,"Activity relationship filter is not supported for this resource");}
        if(r.name().equals("interactionlogs"))catalog.require("interactionservices",auth);
        var result=((JpaSpecificationExecutor)repo(r)).findAll((org.springframework.data.jpa.domain.Specification)(root,query,cb)->{
            List<Predicate> all=new ArrayList<>();
            var ids=catalog.policy.recordIds(auth,r.name(),"read");if(ids!=null)all.add(ids.isEmpty()?cb.disjunction():root.get("id").in(ids));
            if(r.name().equals("interactionlogs")){var parents=catalog.policy.recordIds(auth,"interactionservices","read");if(parents!=null)all.add(parents.isEmpty()?cb.disjunction():root.get("interactionid").in(parents));}
            if(clientId!=null){
                if(Set.of("contactclients","contracts").contains(r.name()))all.add(cb.equal(root.get("clientid"),clientId));
                else if(Set.of("interactionservices","requests").contains(r.name())){var contacts=query.subquery(Integer.class);var cc=contacts.from(com.bondcrm.model.ContactclientsRecord.class);contacts.select(cc.get("id")).where(cb.equal(cc.get("clientid"),clientId));all.add(root.get("clientcontactid").in(contacts));}
                else {var interactions=query.subquery(Integer.class);var i=interactions.from(com.bondcrm.model.InteractionservicesRecord.class);var contacts=interactions.subquery(Integer.class);var cc=contacts.from(com.bondcrm.model.ContactclientsRecord.class);contacts.select(cc.get("id")).where(cb.equal(cc.get("clientid"),clientId));interactions.select(i.get("id")).where(i.get("clientcontactid").in(contacts));all.add(root.get("interactionid").in(interactions));}
            }
            if(contactId!=null)all.add(cb.equal(root.get("clientcontactid"),contactId));
            if(interactionId!=null)all.add(cb.equal(root.get("interactionid"),interactionId));
            if(potentialClientId!=null)all.add(cb.equal(root.get("potentialclient"),potentialClientId));
            if(potentialContactId!=null)all.add(cb.equal(root.get("contactid"),potentialContactId));
            if(r.columns().stream().anyMatch(c->c.name().equals("isactive"))) all.add(cb.equal(root.get("isactive"),active));
            if(q!=null&&!q.isBlank()) {
                var text=r.columns().stream().filter(c->(c.type().startsWith("varchar")||c.type().equals("text"))&&!c.name().equals("userpass")).map(c->cb.like(cb.lower(root.get(c.name())),"%"+q.toLowerCase(Locale.ROOT).replace("\\","\\\\").replace("%","\\%").replace("_","\\_")+"%",'\\')).toArray(Predicate[]::new);
                all.add(cb.or(text));
            }
            for(var filter:filters.entrySet())try{
                var path=root.get(filter.getKey());Class<?> fieldType=type(r).getField(filter.getKey()).getType();String raw=filter.getValue();
                if(fieldType==String.class)all.add(cb.equal(cb.lower(path),raw.toLowerCase(Locale.ROOT)));
                else if(fieldType==LocalDateTime.class&&raw.length()==10){LocalDate day=LocalDate.parse(raw);all.add(cb.greaterThanOrEqualTo(path.as(LocalDateTime.class),day.atStartOfDay()));all.add(cb.lessThan(path.as(LocalDateTime.class),day.plusDays(1).atStartOfDay()));}
                else all.add(cb.equal(path,mapper.convertValue(raw,fieldType)));
            }catch(ResponseStatusException ex){throw ex;}catch(Exception ex){throw new ResponseStatusException(BAD_REQUEST,"Invalid filter value for "+filter.getKey());}
            for(var filter:containsFilters.entrySet()){String pattern="%"+filter.getValue().toLowerCase(Locale.ROOT).replace("\\","\\\\").replace("%","\\%").replace("_","\\_")+"%";all.add(cb.like(cb.lower(root.get(filter.getKey())),pattern,'\\'));}
            return cb.and(all.toArray(Predicate[]::new));
        },PageRequest.of(page,size,Sort.by(new Sort.Order(Sort.Direction.fromString(direction),sort))));
        return Map.of("items",result.getContent(),"total",result.getTotalElements(),"totalPages",result.getTotalPages(),"page",page,"size",size,"hasNext",result.hasNext(),"hasPrevious",result.hasPrevious(),"sort",sort,"direction",direction.toLowerCase(Locale.ROOT));
    }
    @Transactional(readOnly=true)
    public Object get(Catalog.Resource r,int id) {var record=repo(r).findById(id);if(record.isEmpty())throw new ResponseStatusException(NOT_FOUND,"Record not found");return record.get();}
    @Transactional
    public Object save(Catalog.Resource r,Integer id,Map<String,Object> data,Authentication auth) {
        catalog.policy.require(auth,r.name(),r.domain(),"write");
        if(id!=null)catalog.policy.record(auth,r.name(),id,"write");
        if(r.readonly()) throw new ResponseStatusException(FORBIDDEN,"Read only resource");
        Object entity;
        try{entity=id==null?type(r).getConstructor().newInstance():get(r,id);}catch(ReflectiveOperationException e){throw new IllegalStateException(e);}
        Object originalLogAuthor=r.name().equals("interactionlogs")?value(entity,"userid"):null;
        if(r.name().equals("interactionlogs")&&id!=null&&data.containsKey("interactionid")&&!Objects.equals(String.valueOf(value(entity,"interactionid")),String.valueOf(data.get("interactionid"))))throw new ResponseStatusException(BAD_REQUEST,"A work log cannot be moved to another interaction");
        if(id!=null&&!Objects.equals(String.valueOf(value(entity,"version")),String.valueOf(data.get("version")) )) throw new ResponseStatusException(CONFLICT,"Record changed; reload before saving");
        Set<String> keys=new HashSet<>();r.columns().forEach(c->keys.add(c.name()));keys.add("password");
        for(String key:data.keySet()) if(!keys.contains(key)) throw new ResponseStatusException(BAD_REQUEST,"Unknown field: "+key);
        for(var field:r.columns()) {
            String n=field.name();
            if(!field.managed()&&data.containsKey(n)) set(entity,n,data.get(n));
            if(n.equals("attributes")&&data.containsKey(n)) set(entity,n,data.get(n));
        }
        if(r.name().equals("users")&&data.get("password") instanceof String password) {
            if(password.length()<10) throw new ResponseStatusException(BAD_REQUEST,"Password needs at least 10 characters");
            set(entity,"userpass",new org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder().encode(password));
            if(id!=null)context.getBean(org.springframework.jdbc.core.JdbcTemplate.class).update("update users set tokenversion=tokenversion+1 where id=?",id);
        }
        var now=LocalDateTime.now();int user=Integer.parseInt(((Jwt)auth.getPrincipal()).getSubject());
        if(r.name().equals("interactionlogs")){
            Object parentId=value(entity,"interactionid");if(!(parentId instanceof Number parent))throw new ResponseStatusException(BAD_REQUEST,"Interaction required");
            catalog.require("interactionservices",auth);catalog.policy.record(auth,"interactionservices",parent.intValue(),"read");
            var parents=context.getBean(org.springframework.jdbc.core.JdbcTemplate.class).queryForList("select isactive,clientcontactid from interactionservices where id=?",parent.intValue());
            if(parents.isEmpty())throw new ResponseStatusException(NOT_FOUND,"Interaction not found");
            if(!Boolean.TRUE.equals(parents.get(0).get("isactive")))throw new ResponseStatusException(BAD_REQUEST,"Interaction is inactive");
            set(entity,"userid",id==null?user:originalLogAuthor);set(entity,"contactid",parents.get(0).get("clientcontactid"));
            if(value(entity,"timeperiod") instanceof Number hours&&(!Double.isFinite(hours.doubleValue())||hours.doubleValue()<0))throw new ResponseStatusException(BAD_REQUEST,"Invalid logged time");
        }
        if(id==null) {set(entity,"createddate",now);set(entity,"usercreated",user);set(entity,"version",0L);if(value(entity,"isactive")==null)set(entity,"isactive",true);if(value(entity,"attributes")==null)set(entity,"attributes",Map.of());}
        set(entity,"modifieddate",now);set(entity,"usermodified",user);
        for(var f:r.columns()) if(f.required()&&!f.identity()&&value(entity,f.name())==null) throw new ResponseStatusException(BAD_REQUEST,"Required: "+f.name());
        for(var f:r.columns())if(value(entity,f.name()) instanceof String text&&f.type().startsWith("varchar(")){int max=Integer.parseInt(f.type().substring(8,f.type().length()-1));if(text.length()>max)throw new ResponseStatusException(BAD_REQUEST,"Field too long: "+f.name());}
        if(r.name().equals("userentitypermission")&&value(entity,"resource") instanceof String resource&&catalog.resources.stream().noneMatch(x->x.name().equals(resource)))throw new ResponseStatusException(BAD_REQUEST,"Unknown permission resource");
        if(value(entity,"datestarted") instanceof LocalDateTime start && value(entity,"datefinished") instanceof LocalDateTime end && end.isBefore(start)) throw new ResponseStatusException(BAD_REQUEST,"Finish date must follow start date");
        if(r.name().equals("interactionservices")&&value(entity,"datestarted") instanceof LocalDateTime start&&value(entity,"datefinished") instanceof LocalDateTime end)set(entity,"period",java.time.Duration.between(start,end).toMinutes()/60.0);
        validateAttributes(r,entity);
        Object result=repo(r).saveAndFlush(entity);
        audit(auth,r.name(),String.valueOf(value(result,"id")),id==null?"CREATE":"UPDATE");
        return result;
    }
    void validateAttributes(Catalog.Resource r,Object entity) {
        Object attributes=value(entity,"attributes");if(!(attributes instanceof Map attrs))return;
        var jdbc=context.getBean(org.springframework.jdbc.core.JdbcTemplate.class);
        for(var f:jdbc.queryForList("select * from dynamicfield where isactive=true and lower(entitytype)=?",r.name())) {
            String key=(String)f.get("fieldkey");Object v=attrs.get(key);
            if(Boolean.TRUE.equals(f.get("required"))&&(v==null||v.toString().isBlank()))throw new ResponseStatusException(BAD_REQUEST,"Required custom field: "+key);
            if(v!=null&&f.get("length") instanceof Number len&&len.intValue()>0&&v.toString().length()>len.intValue())throw new ResponseStatusException(BAD_REQUEST,"Custom field too long: "+key);
            if(v!=null&&f.get("regex") instanceof String regex&&!regex.isBlank())try{if(!v.toString().matches(regex))throw new ResponseStatusException(BAD_REQUEST,"Invalid custom field: "+key);}catch(java.util.regex.PatternSyntaxException ex){throw new ResponseStatusException(BAD_REQUEST,"Invalid configured pattern for "+key);}
            if(v!=null&&f.get("type") instanceof String type)try{switch(type.toLowerCase()){case "number","integer" -> new java.math.BigDecimal(v.toString());case "date" -> java.time.LocalDate.parse(v.toString());case "boolean" -> {if(!(v instanceof Boolean))throw new IllegalArgumentException();}default -> {}}}catch(Exception ex){throw new ResponseStatusException(BAD_REQUEST,"Invalid custom field type: "+key);}
            if(v!=null&&"choice".equalsIgnoreCase(String.valueOf(f.get("type")))&&f.get("attributes")!=null)try{var choices=mapper.readValue(f.get("attributes").toString(),Map.class);if(!choices.isEmpty()&&!choices.containsKey(v.toString()))throw new ResponseStatusException(BAD_REQUEST,"Invalid custom field choice: "+key);}catch(com.fasterxml.jackson.core.JsonProcessingException ex){throw new ResponseStatusException(BAD_REQUEST,"Invalid choices configuration: "+key);}
        }
    }
    @Transactional
    public void deactivate(Catalog.Resource r,int id,Authentication auth) {
        catalog.policy.require(auth,r.name(),r.domain(),"write");catalog.policy.record(auth,r.name(),id,"write");
        if(r.readonly())throw new ResponseStatusException(FORBIDDEN,"Read only resource");
        Object e=get(r,id);if(r.name().equals("interactionlogs")){catalog.require("interactionservices",auth);catalog.policy.record(auth,"interactionservices",((Number)value(e,"interactionid")).intValue(),"read");}set(e,"isactive",false);set(e,"modifieddate",LocalDateTime.now());repo(r).saveAndFlush(e);audit(auth,r.name(),String.valueOf(id),"DEACTIVATE");
    }
    void audit(Authentication auth,String resource,String id,String action) {
        context.getBean(org.springframework.jdbc.core.JdbcTemplate.class).update("insert into eventlog(log_timestamp,username,objecttype,objectid,action) values(current_timestamp,?,?,?,?)",auth.getName(),resource,id,action);
    }
}
