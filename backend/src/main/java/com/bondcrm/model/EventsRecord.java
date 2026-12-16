package com.bondcrm.model;
import jakarta.persistence.*;
@Entity @Table(name="events")
public class EventsRecord {
@Id @GeneratedValue(strategy=GenerationType.IDENTITY) @Column(name="id") public Integer id;
@Column(name="contactid") public Integer contactid;
@Column(name="contactway", length=50) public String contactway;
@Column(name="contactdate") public java.time.LocalDateTime contactdate;
@Column(name="category") public Integer category;
@Column(name="usercreated") public Integer usercreated;
@Column(name="information", length=1000) public String information;
@Column(name="recontact") public Boolean recontact;
@Column(name="recontactdate") public java.time.LocalDateTime recontactdate;
@Column(name="recontactway") public Integer recontactway;
@Column(name="isactive") public Boolean isactive;
@Column(name="createddate") public java.time.LocalDateTime createddate;
@Column(name="modifieddate") public java.time.LocalDateTime modifieddate;
@Version @Column(name="version") public Long version;
@Column(name="usermodified") public Integer usermodified;
@org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.JSON) @Column(name="attributes") public java.util.Map<String,Object> attributes;
@ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="contactid",insertable=false,updatable=false) @com.fasterxml.jackson.annotation.JsonIgnore public PotentialcontactsRecord contactidRelation;
@ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="category",insertable=false,updatable=false) @com.fasterxml.jackson.annotation.JsonIgnore public EventcategoriesRecord categoryRelation;
}
