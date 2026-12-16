package com.bondcrm.security;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.*;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.server.resource.authentication.*;
@Configuration
public class SecurityConfig {
    @Bean SecretKeySpec secret(@Value("${crm.jwt-secret}")String secret){if(secret.length()<32)throw new IllegalArgumentException("CRM_JWT_SECRET must contain at least 32 characters");return new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8),"HmacSHA256");}
    @Bean JwtDecoder decoder(SecretKeySpec key){var decoder=NimbusJwtDecoder.withSecretKey(key).macAlgorithm(MacAlgorithm.HS256).build();decoder.setJwtValidator(JwtValidators.createDefaultWithIssuer("bond-crm"));return decoder;}
    @Bean SecurityFilterChain security(HttpSecurity http,org.springframework.jdbc.core.JdbcTemplate jdbc)throws Exception{
        org.springframework.core.convert.converter.Converter<Jwt,org.springframework.security.authentication.AbstractAuthenticationToken> converter=jwt->{
            int id;try{id=Integer.parseInt(jwt.getSubject());}catch(Exception e){throw new org.springframework.security.oauth2.core.OAuth2AuthenticationException("Invalid subject");}
            var users=jdbc.queryForList("select tokenversion from users where id=? and isactive=true",id);
            Number ver=jwt.getClaim("ver");
            if(users.isEmpty()||ver==null||((Number)users.get(0).get("tokenversion")).intValue()!=ver.intValue())throw new org.springframework.security.oauth2.core.OAuth2AuthenticationException("Account inactive or token revoked");
            var authorities=jdbc.queryForList("select r.name from roles r join user_roles ur on ur.role=r.id where ur.userid=? and r.isactive=true",String.class,id).stream().map(r->new org.springframework.security.core.authority.SimpleGrantedAuthority("ROLE_"+r)).toList();
            return new JwtAuthenticationToken(jwt,authorities,jwt.getSubject());
        };
        return http.csrf(c->c.disable()).requestCache(c->c.disable()).sessionManagement(s->s.sessionCreationPolicy(SessionCreationPolicy.STATELESS)).authorizeHttpRequests(a->a.requestMatchers("/actuator/health","/api/auth/login","/error").permitAll().anyRequest().authenticated()).oauth2ResourceServer(o->o.jwt(j->j.jwtAuthenticationConverter(converter))).build();
    }
}
