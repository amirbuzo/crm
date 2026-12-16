package com.bondcrm.api;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import org.springframework.security.core.Authentication;
import org.springframework.web.server.ResponseStatusException;
import java.util.*;
import static org.springframework.http.HttpStatus.*;

@Component
public class Catalog {
    public record Field(String name, String type, boolean required, boolean identity, boolean managed, String reference) {}
    public record Resource(String name, String label, List<Field> columns, List<String> roles, boolean readonly, String domain) {}
    public final List<Resource> resources;
    public final String domain;
    public final com.bondcrm.security.AccessPolicy policy;
    public Catalog(ObjectMapper mapper,com.bondcrm.security.AccessPolicy policy) throws Exception {
        this.policy=policy;
        this.domain="all";
        try(var stream=new ClassPathResource("catalog.json").getInputStream()) {
            resources=mapper.readValue(stream,new TypeReference<List<Resource>>(){});
        }
    }
    public boolean allowed(Resource r, Authentication auth) {
        return auth != null && policy.allowed(auth,r.name,r.domain,"read") && auth.getAuthorities().stream().anyMatch(a -> r.roles.contains(a.getAuthority().replace("ROLE_","")));
    }
    public Resource require(String name, Authentication auth) {
        var r=resources.stream().filter(x->x.name.equals(name)).findFirst().orElseThrow(()->new ResponseStatusException(NOT_FOUND,"Unknown resource"));
        if(!allowed(r,auth)) throw new ResponseStatusException(FORBIDDEN,"Resource access denied");
        return r;
    }
}
