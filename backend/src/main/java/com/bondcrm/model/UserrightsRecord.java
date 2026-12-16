package com.bondcrm.model;
import jakarta.persistence.*;
@Entity @Table(name="userrights")
public class UserrightsRecord {
@Id @GeneratedValue(strategy=GenerationType.IDENTITY) @Column(name="id") public Integer id;
@Column(name="name", length=50) public String name;
@Column(name="description", length=200) public String description;
@Column(name="roleid") public Integer roleid;
@Version @Column(name="version") public Long version;
@Column(name="createddate") public java.time.LocalDateTime createddate;
@Column(name="isactive") public Boolean isactive;
@Column(name="modifieddate") public java.time.LocalDateTime modifieddate;
@Column(name="usercreated") public Integer usercreated;
@Column(name="usermodified") public Integer usermodified;
@org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.JSON) @Column(name="attributes") public java.util.Map<String,Object> attributes;
@ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="roleid",insertable=false,updatable=false) @com.fasterxml.jackson.annotation.JsonIgnore public RolesRecord roleidRelation;
}
