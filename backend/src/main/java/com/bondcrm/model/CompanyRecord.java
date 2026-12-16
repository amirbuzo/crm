package com.bondcrm.model;
import jakarta.persistence.*;
@Entity @Table(name="company")
public class CompanyRecord {
@Id @GeneratedValue(strategy=GenerationType.IDENTITY) @Column(name="id") public Integer id;
@Column(name="nipt", length=250) public String nipt;
@Column(name="name", length=250) public String name;
@Column(name="status", length=250) public String status;
@Column(name="representative", length=250) public String representative;
@Column(name="region", length=250) public String region;
@Column(name="createddate") public java.time.LocalDateTime createddate;
@Column(name="modifieddate") public java.time.LocalDateTime modifieddate;
@Version @Column(name="version") public Long version;
@Column(name="isactive") public Boolean isactive;
@Column(name="usercreated") public Integer usercreated;
@Column(name="usermodified") public Integer usermodified;
@org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.JSON) @Column(name="attributes") public java.util.Map<String,Object> attributes;
}
