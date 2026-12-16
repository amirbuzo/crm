package com.infocrm.ai;

import static org.springframework.http.HttpStatus.*;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.*;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

@Component
public class IdentityPolicy {
  public record Identity(int userId, long version, String tenant) {}

  public record Module(String name, List<String> roles, String domain) {}

  public record Snapshot(
      Identity identity,
      Set<String> roles,
      List<Map<String, Object>> permissions,
      List<Map<String, Object>> grants) {
    public String fingerprint() {
      return roles.toString() + permissions.toString() + grants.toString();
    }
  }

  private final JdbcTemplate jdbc;
  private final AiProperties properties;
  private final ReadOnlyDatabase database;
  private final Map<String, Module> modules = new LinkedHashMap<>();

  public IdentityPolicy(
      JdbcTemplate jdbc, AiProperties properties, ObjectMapper mapper, ReadOnlyDatabase database)
      throws Exception {
    this.jdbc = jdbc;
    this.properties = properties;
    this.database = database;
    try (var in = new ClassPathResource("crm-modules.json").getInputStream()) {
      for (Module module : mapper.readValue(in, Module[].class)) modules.put(module.name, module);
    }
  }

  public Identity fromJwt(Jwt jwt) {
    try {
      if (!properties.issuer().equals(jwt.getClaimAsString("iss")) || jwt.getExpiresAt() == null)
        throw new IllegalArgumentException();
      String subject = jwt.getSubject();
      if (subject == null || !subject.matches("[1-9][0-9]{0,9}"))
        throw new IllegalArgumentException();
      Object version = jwt.getClaims().get("ver");
      if (!(version instanceof Number number) || !number.toString().matches("0|[1-9][0-9]{0,18}"))
        throw new IllegalArgumentException();
      Object claim = jwt.getClaims().get(properties.tenantClaim());
      if (properties.requireTenantClaim() && claim == null
          || claim != null && !properties.tenant().equals(claim))
        throw new IllegalArgumentException();
      // Legacy tokens have no tenant claim. A verified issuer is mapped to this ONE database
      // tenant.
      return new Identity(
          Integer.parseInt(subject), Long.parseLong(number.toString()), properties.tenant());
    } catch (ResponseStatusException ex) {
      throw ex;
    } catch (Exception ex) {
      throw new ResponseStatusException(UNAUTHORIZED, "Invalid identity");
    }
  }

  public Snapshot snapshot(Identity identity) {
    database.verify();
    if (!properties.tenant().equals(identity.tenant()))
      throw new ResponseStatusException(FORBIDDEN, "Tenant unavailable");
    var users =
        jdbc.queryForList(
            "select tokenversion from ai_read.identity_users where id=? and isactive=true",
            identity.userId());
    if (users.isEmpty()
        || ((Number) users.getFirst().get("tokenversion")).longValue() != identity.version())
      throw new ResponseStatusException(UNAUTHORIZED, "Account inactive or token revoked");
    Set<String> roles =
        new TreeSet<>(
            jdbc.queryForList(
                "select r.name from ai_read.roles r join ai_read.user_roles ur on ur.role=r.id"
                    + " where ur.userid=? and r.isactive=true order by r.name",
                String.class,
                identity.userId()));
    var permissions =
        jdbc.queryForList(
            "select id,rightname,readright from ai_read.permissions where userrefid=? and"
                + " isactive=true and rightactive=true order by id",
            identity.userId());
    var grants =
        jdbc.queryForList(
            "select id,resource,entityid,readright from ai_read.record_permissions where"
                + " userrefid=? and isactive=true order by id",
            identity.userId());
    return new Snapshot(identity, Collections.unmodifiableSet(roles), permissions, grants);
  }

  public boolean allowed(Snapshot snapshot, String resource) {
    if (snapshot.roles.contains("ADMIN")) return true;
    Module module = modules.get(resource);
    if (module == null || Collections.disjoint(snapshot.roles, module.roles)) return false;
    return snapshot.permissions.stream()
        .filter(
            p ->
                List.of(resource, module.domain, "*")
                    .contains(String.valueOf(p.get("rightname")).toLowerCase(Locale.ROOT)))
        .allMatch(p -> Boolean.TRUE.equals(p.get("readright")));
  }

  public void require(Snapshot snapshot, String resource) {
    if (!allowed(snapshot, resource))
      throw new ResponseStatusException(FORBIDDEN, "CRM module access denied");
  }

  public String predicate(Snapshot snapshot, String resource, MapSqlParameterSource params) {
    if (!allowed(snapshot, resource)) return "false";
    if (snapshot.roles.contains("ADMIN")) return "isactive=true";
    var grants = snapshot.grants.stream().filter(g -> resource.equals(g.get("resource"))).toList();
    if (grants.isEmpty()) return "isactive=true";
    var ids =
        grants.stream()
            .filter(g -> Boolean.TRUE.equals(g.get("readright")))
            .map(g -> ((Number) g.get("entityid")).intValue())
            .toList();
    if (ids.isEmpty()) return "false";
    params.addValue("ids_" + resource, ids);
    return "isactive=true and id in (:ids_" + resource + ")";
  }
}
