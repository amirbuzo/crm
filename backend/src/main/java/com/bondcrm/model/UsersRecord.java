package com.bondcrm.model;
import jakarta.persistence.*;
@Entity @Table(name="users")
public class UsersRecord {
@Id @GeneratedValue(strategy=GenerationType.IDENTITY) @Column(name="id") public Integer id;
@Column(name="name", length=50) public String name;
@Column(name="surname", length=50) public String surname;
@Column(name="username", length=50) public String username;
@com.fasterxml.jackson.annotation.JsonIgnore @Column(name="userpass", length=255) public String userpass;
@Column(name="address", length=50) public String address;
@Column(name="phone", length=50) public String phone;
@Column(name="mobile", length=50) public String mobile;
@Column(name="type", length=50) public String type;
@Column(name="userid") public Integer userid;
@Column(name="createddate") public java.time.LocalDateTime createddate;
@Column(name="modifieddate") public java.time.LocalDateTime modifieddate;
@Column(name="deleted") public Integer deleted;
@Column(name="isactive") public Boolean isactive;
@Column(name="theme", length=50) public String theme;
@Column(name="language", length=50) public String language;
@Column(name="currency", length=50) public String currency;
@Version @Column(name="version") public Long version;
@Column(name="usercreated") public Integer usercreated;
@Column(name="usermodified") public Integer usermodified;
@org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.JSON) @Column(name="attributes") public java.util.Map<String,Object> attributes;
@Column(name="dateformat", length=50) public String dateformat;
@Column(name="email", length=100) public String email;
@Column(name="gender") public Boolean gender;
@Column(name="birthday") public java.time.LocalDateTime birthday;
}
