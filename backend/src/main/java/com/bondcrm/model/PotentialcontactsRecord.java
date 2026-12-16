package com.bondcrm.model;
import jakarta.persistence.*;
@Entity @Table(name="potentialcontacts")
public class PotentialcontactsRecord {
@Id @GeneratedValue(strategy=GenerationType.IDENTITY) @Column(name="id") public Integer id;
@Column(name="potentialclient") public Integer potentialclient;
@Column(name="name", length=50) public String name;
@Column(name="surname", length=50) public String surname;
@Column(name="phone", length=50) public String phone;
@Column(name="mobilephone", length=50) public String mobilephone;
@Column(name="email", length=70) public String email;
@Column(name="priority") public Integer priority;
@Column(name="address", length=100) public String address;
@Column(name="userassign") public Integer userassign;
@Column(name="category") public Integer category;
@Column(name="referenca") public Integer referenca;
@Column(name="usercreated") public Integer usercreated;
@Column(name="information", columnDefinition="text") public String information;
@Column(name="status") public Integer status;
@Column(name="isactive") public Boolean isactive;
@Column(name="createddate") public java.time.LocalDateTime createddate;
@Column(name="modifieddate") public java.time.LocalDateTime modifieddate;
@Version @Column(name="version") public Long version;
@Column(name="usermodified") public Integer usermodified;
@org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.JSON) @Column(name="attributes") public java.util.Map<String,Object> attributes;
@ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="potentialclient",insertable=false,updatable=false) @com.fasterxml.jackson.annotation.JsonIgnore public PotentialclientsRecord potentialclientRelation;
@ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="category",insertable=false,updatable=false) @com.fasterxml.jackson.annotation.JsonIgnore public PotentialcontactcategoriesRecord categoryRelation;
@ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="referenca",insertable=false,updatable=false) @com.fasterxml.jackson.annotation.JsonIgnore public ReferencaRecord referencaRelation;
}
