package com.bondcrm.identity;
import org.springframework.stereotype.Component;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.ApplicationArguments;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
@Component
public class Bootstrap implements ApplicationRunner {
    final JdbcTemplate jdbc;final String password;
    public Bootstrap(JdbcTemplate jdbc,@Value("${crm.admin-password}") String password){this.jdbc=jdbc;this.password=password;}
    public void run(ApplicationArguments args){
        for(String role:new String[]{"ADMIN","SUPERUSER","EMPLOYEE","MANAGER","CONTRACT","MARKETING","HUMANRESOURCES"})jdbc.update("insert into roles(name,description,isactive) select ?,?,true where not exists(select 1 from roles where name=?)",role,role,role);
        if(jdbc.queryForObject("select count(*) from users",Long.class)==0){
            if(password.length()<10)throw new IllegalArgumentException("Set CRM_ADMIN_PASSWORD (at least 10 characters) for first startup");
            jdbc.update("insert into users(name,surname,username,userpass,address,phone,mobile,type,userid,deleted,isactive) values('CRM','Administrator','admin',?,'','','','ADMIN',0,0,true)",new BCryptPasswordEncoder().encode(password));
            jdbc.update("insert into user_roles(userid,role) select u.id,r.id from users u,roles r where u.username='admin' and r.name='ADMIN'");
        }
    }
}
