package com.bondcrm.security;
import org.springframework.stereotype.Component;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.web.server.ResponseStatusException;
import java.util.*;
import static org.springframework.http.HttpStatus.*;
@Component
public class AccessPolicy {
    final JdbcTemplate jdbc;
    public AccessPolicy(JdbcTemplate jdbc){this.jdbc=jdbc;}
    public boolean admin(Authentication a){return a!=null&&a.getAuthorities().stream().anyMatch(x->x.getAuthority().equals("ROLE_ADMIN"));}
    public boolean allowed(Authentication a,String resource,String domain,String action){
        if(admin(a))return true;if(a==null)return false;
        var rules=jdbc.queryForList("select p.readright,p.writeright,p.executeright from userpermission p join userrights r on r.id=p.rightrefid where p.userrefid=? and p.isactive=true and r.isactive=true and lower(r.name) in (?,?, '*')",Integer.valueOf(a.getName()),resource,domain);
        return rules.stream().allMatch(r->Boolean.TRUE.equals(r.get(action.equals("write")?"writeright":action.equals("execute")?"executeright":"readright")));
    }
    public void require(Authentication a,String resource,String domain,String action){if(!allowed(a,resource,domain,action))throw new ResponseStatusException(FORBIDDEN,"Permission denied");}
    public Set<Integer> recordIds(Authentication a,String resource,String action){
        if(admin(a))return null;
        var all=jdbc.queryForList("select entityid,readright,writeright from userentitypermission where userrefid=? and resource=? and isactive=true",Integer.valueOf(a.getName()),resource);
        if(all.isEmpty())return null;Set<Integer> result=new HashSet<>();
        for(var r:all)if(Boolean.TRUE.equals(r.get(action.equals("write")?"writeright":"readright")))result.add(((Number)r.get("entityid")).intValue());return result;
    }
    public void record(Authentication a,String resource,int id,String action){var ids=recordIds(a,resource,action);if(ids!=null&&!ids.contains(id))throw new ResponseStatusException(FORBIDDEN,"Record access denied");}
}
