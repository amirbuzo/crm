package com.bondcrm.model;
import jakarta.persistence.*;
@Entity @Table(name="interactionservices")
public class InteractionservicesRecord {
@Id @GeneratedValue(strategy=GenerationType.IDENTITY) @Column(name="id") public Integer id;
@Column(name="clientcontactid") public Integer clientcontactid;
@Column(name="usermodified") public Integer usermodified;
@Column(name="place") public Integer place;
@Column(name="datestarted") public java.time.LocalDateTime datestarted;
@Column(name="datefinished") public java.time.LocalDateTime datefinished;
@Column(name="aimid") public Integer aimid;
@Column(name="userdescription", columnDefinition="text") public String userdescription;
@Column(name="status") public Integer status;
@Column(name="priority") public Integer priority;
@Column(name="contract") public Boolean contract;
@Column(name="price") public Double price;
@Column(name="othercost") public Double othercost;
@Column(name="currency") public Integer currency;
@Column(name="exchangerate") public Double exchangerate;
@Column(name="period") public Double period;
@Column(name="usercreated") public Integer usercreated;
@Column(name="categoryid") public Integer categoryid;
@Column(name="isactive") public Boolean isactive;
@Column(name="createddate") public java.time.LocalDateTime createddate;
@Column(name="modifieddate") public java.time.LocalDateTime modifieddate;
@Version @Column(name="version") public Long version;
@org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.JSON) @Column(name="attributes") public java.util.Map<String,Object> attributes;
@ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="aimid",insertable=false,updatable=false) @com.fasterxml.jackson.annotation.JsonIgnore public AimsRecord aimidRelation;
@ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="priority",insertable=false,updatable=false) @com.fasterxml.jackson.annotation.JsonIgnore public PrioritiesRecord priorityRelation;
@ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="categoryid",insertable=false,updatable=false) @com.fasterxml.jackson.annotation.JsonIgnore public InteractioncategoriesRecord categoryidRelation;
}
