package com.infocrm.ai;

import static org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

@Component
public class ReadOnlyDatabase {
  private final JdbcTemplate jdbc;

  public ReadOnlyDatabase(JdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  public void verify() {
    boolean unsafe =
        Boolean.TRUE.equals(
            jdbc.queryForObject(
                """
                select exists(select 1 from pg_roles where pg_has_role(current_user,oid,'MEMBER')
                    and (rolsuper or rolcreatedb or rolcreaterole or rolreplication or rolbypassrls))
                  or exists(select 1 from pg_class c join pg_namespace n on n.oid=c.relnamespace where n.nspname='ai_read'
                    and c.relkind in('r','p','v','m') and has_table_privilege(current_user,c.oid,'INSERT,UPDATE,DELETE,TRUNCATE,REFERENCES,TRIGGER'))
                  or not has_table_privilege(current_user,'ai_read.clients','SELECT')
                  or exists(select 1 from pg_class c join pg_namespace n on n.oid=c.relnamespace where n.nspname='public'
                    and c.relkind in('r','p','v','m') and has_table_privilege(current_user,c.oid,'INSERT,UPDATE,DELETE,TRUNCATE,REFERENCES,TRIGGER'))
                  or has_schema_privilege(current_user,'public','CREATE') or has_schema_privilege(current_user,'ai_read','CREATE')
                  or current_setting('default_transaction_read_only')<>'on'
                """,
                Boolean.class));
    if (unsafe)
      throw new ResponseStatusException(
          SERVICE_UNAVAILABLE, "Dedicated read-only database credentials are required");
  }
}
