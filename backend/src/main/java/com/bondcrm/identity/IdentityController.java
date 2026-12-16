package com.bondcrm.identity;
import com.bondcrm.api.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import javax.crypto.spec.SecretKeySpec;
import java.time.Instant;
import java.util.*;
import org.springframework.security.core.Authentication;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.*;
@RestController @RequestMapping("/api")
public class IdentityController {
    final JdbcTemplate jdbc;final JwtEncoder encoder;
    public IdentityController(JdbcTemplate jdbc,SecretKeySpec secret){this.jdbc=jdbc;this.encoder=new NimbusJwtEncoder(new ImmutableSecret<>(secret));}
    @PostMapping("/auth/login") public Object login(@RequestBody Map<String,String> body){
        var users=jdbc.queryForList("select id,username,userpass,tokenversion from users where username=? and isactive=true",body.get("username"));
        if(users.isEmpty()||body.get("password")==null||!new BCryptPasswordEncoder().matches(body.get("password"),(String)users.get(0).get("userpass")))throw new ResponseStatusException(UNAUTHORIZED,"Invalid username or password");
        var user=users.get(0);var roles=jdbc.queryForList("select r.name from roles r join user_roles ur on ur.role=r.id where ur.userid=? and r.isactive=true",String.class,user.get("id"));var now=Instant.now();
        var claims=JwtClaimsSet.builder().issuer("bond-crm").subject(user.get("id").toString()).issuedAt(now).expiresAt(now.plusSeconds(1800)).claim("username",user.get("username")).claim("roles",roles).claim("ver",user.get("tokenversion")).build();
        return Map.of("token",encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(),claims)).getTokenValue(),"username",user.get("username"),"roles",roles,"expiresIn",1800);
    }
    void admin(Authentication a){if(a.getAuthorities().stream().noneMatch(x->x.getAuthority().equals("ROLE_ADMIN")))throw new ResponseStatusException(FORBIDDEN,"Administrator required");}
    @GetMapping("/users/{id}/roles") public Object roles(@PathVariable int id,Authentication a){admin(a);return jdbc.queryForList("select role from user_roles where userid=?",Integer.class,id);}
    @PutMapping("/users/{id}/roles") @org.springframework.transaction.annotation.Transactional public Object roles(@PathVariable int id,@RequestBody List<Integer> roles,Authentication a){admin(a);jdbc.update("delete from user_roles where userid=?",id);for(int role:new HashSet<>(roles))jdbc.update("insert into user_roles(userid,role) values(?,?)",id,role);return roles;}
}
