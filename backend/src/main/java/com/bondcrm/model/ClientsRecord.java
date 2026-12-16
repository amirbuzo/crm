package com.bondcrm.model;
import jakarta.persistence.*;
@Entity @Table(name="clients")
public class ClientsRecord {
@Id @GeneratedValue(strategy=GenerationType.IDENTITY) @Column(name="id") public Integer id;
@Column(name="clientname", length=50) public String clientname;
@Column(name="legalstatus", length=50) public String legalstatus;
@Column(name="bussinesstype") public Integer bussinesstype;
@Column(name="phone", length=50) public String phone;
@Column(name="mobilephone", length=50) public String mobilephone;
@Column(name="administrator", length=50) public String administrator;
@Column(name="nipt", length=50) public String nipt;
@Column(name="otherinformation", columnDefinition="text") public String otherinformation;
@Column(name="priority") public Integer priority;
@Column(name="clientsincedate") public java.time.LocalDateTime clientsincedate;
@Column(name="fax", length=50) public String fax;
@Column(name="address", length=100) public String address;
@Column(name="email", length=70) public String email;
@Column(name="website", length=80) public String website;
@Column(name="city") public Integer city;
@Column(name="numberofemployee") public Integer numberofemployee;
@Column(name="status") public Integer status;
@Column(name="useridassistent") public Integer useridassistent;
@Column(name="usermodified") public Integer usermodified;
@Column(name="usercreated") public Integer usercreated;
@Column(name="isactive") public Boolean isactive;
@Column(name="createddate") public java.time.LocalDateTime createddate;
@Column(name="modifieddate") public java.time.LocalDateTime modifieddate;
@Version @Column(name="version") public Long version;
@org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.JSON) @Column(name="attributes") public java.util.Map<String,Object> attributes;
}
