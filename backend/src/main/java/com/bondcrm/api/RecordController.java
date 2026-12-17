package com.bondcrm.api;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import java.util.*;
@RestController @RequestMapping("/api")
public class RecordController {
    final Catalog catalog;final RecordService service;
    public RecordController(Catalog catalog,RecordService service){this.catalog=catalog;this.service=service;}
    @GetMapping("/catalog") public Object catalog(Authentication a){return catalog.resources.stream().filter(r->catalog.allowed(r,a)).toList();}
    @GetMapping("/me") public Object me(Authentication a){return Map.of("id",a.getName(),"roles",a.getAuthorities());}
    @GetMapping("/records/{resource}") public Object list(@PathVariable String resource,@RequestParam(defaultValue="") String q,@RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="25") int size,@RequestParam(defaultValue="true") boolean active,@RequestParam(defaultValue="id") String sort,@RequestParam(defaultValue="desc") String direction,@RequestParam(required=false) Integer clientId,@RequestParam(required=false) Integer contactId,@RequestParam(required=false) Integer interactionId,@RequestParam(required=false) Integer potentialClientId,@RequestParam(required=false) Integer potentialContactId,@RequestParam Map<String,String> params,Authentication a){return service.list(catalog.require(resource,a),q,page,size,active,sort,direction,clientId,contactId,interactionId,potentialClientId,potentialContactId,params,a);}
    @GetMapping("/records/{resource}/{id}") public Object get(@PathVariable String resource,@PathVariable int id,Authentication a){catalog.policy.record(a,resource,id,"read");Object row=service.get(catalog.require(resource,a),id);if(row instanceof com.bondcrm.model.InteractionlogsRecord log){catalog.require("interactionservices",a);catalog.policy.record(a,"interactionservices",log.interactionid,"read");}return row;}
    @PostMapping("/records/{resource}") @ResponseStatus(HttpStatus.CREATED) public Object create(@PathVariable String resource,@RequestBody Map<String,Object> data,Authentication a){return service.save(catalog.require(resource,a),null,data,a);}
    @PutMapping("/records/{resource}/{id}") public Object update(@PathVariable String resource,@PathVariable int id,@RequestBody Map<String,Object> data,Authentication a){return service.save(catalog.require(resource,a),id,data,a);}
    @DeleteMapping("/records/{resource}/{id}") @ResponseStatus(HttpStatus.NO_CONTENT) public void delete(@PathVariable String resource,@PathVariable int id,Authentication a){service.deactivate(catalog.require(resource,a),id,a);}
}
