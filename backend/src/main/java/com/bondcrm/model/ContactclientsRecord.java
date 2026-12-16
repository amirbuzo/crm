package com.bondcrm.model;
import jakarta.persistence.*;
@Entity @Table(name="contactclients")
public class ContactclientsRecord {
@Column(name="clientid") public Integer clientid;
@Id @GeneratedValue(strategy=GenerationType.IDENTITY) @Column(name="id") public Integer id;
@Column(name="name", length=50) public String name;
@Column(name="surname", length=50) public String surname;
@Column(name="position", length=50) public String position;
@Column(name="departament", length=50) public String departament;
@Column(name="email", length=100) public String email;
@Column(name="officeaddress", length=100) public String officeaddress;
@Column(name="information", columnDefinition="text") public String information;
@Column(name="officenumber", length=100) public String officenumber;
@Column(name="mobilephone", length=100) public String mobilephone;
@Column(name="fax", length=100) public String fax;
@Column(name="usermodified") public Integer usermodified;
@Column(name="usercreated") public Integer usercreated;
@Column(name="isactive") public Boolean isactive;
@Column(name="createddate") public java.time.LocalDateTime createddate;
@Column(name="modifieddate") public java.time.LocalDateTime modifieddate;
@Version @Column(name="version") public Long version;
@org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.JSON) @Column(name="attributes") public java.util.Map<String,Object> attributes;
@ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="clientid",insertable=false,updatable=false) @com.fasterxml.jackson.annotation.JsonIgnore public ClientsRecord clientidRelation;
}
