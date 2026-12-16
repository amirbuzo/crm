package com.bondcrm.api;
import org.springframework.web.bind.annotation.*;
import org.springframework.jdbc.core.JdbcTemplate;
import java.util.*;
@RestController @RequestMapping("/api")
public class StaffController {
    final JdbcTemplate jdbc;public StaffController(JdbcTemplate jdbc){this.jdbc=jdbc;}
    @GetMapping("/staff") public Object directory(){return jdbc.queryForList("select u.id,u.name,u.surname,coalesce(string_agg(r.name,', ' order by r.name),'Staff') as roles from users u left join user_roles ur on ur.userid=u.id left join roles r on r.id=ur.role and r.isactive=true where u.isactive=true group by u.id,u.name,u.surname order by u.name,u.surname");}
}
