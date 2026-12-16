package com.bondcrm.model;
import jakarta.persistence.*;
@Entity @Table(name="interactionlogs")
public class InteractionlogsRecord {
@Id @GeneratedValue(strategy=GenerationType.IDENTITY) @Column(name="id") public Integer id;
@Column(name="interactionid") public Integer interactionid;
@Column(name="userid") public Integer userid;
@Column(name="note", columnDefinition="text") public String note;
@Column(name="interactionstatus") public Integer interactionstatus;
@Column(name="timeperiod") public Double timeperiod;
@Column(name="interactiontype") public Integer interactiontype;
@Column(name="contactid") public Integer contactid;
@Column(name="type") public Integer type;
@Column(name="createddate") public java.time.LocalDateTime createddate;
@Column(name="modifieddate") public java.time.LocalDateTime modifieddate;
@Version @Column(name="version") public Long version;
@Column(name="isactive") public Boolean isactive;
@Column(name="usercreated") public Integer usercreated;
@Column(name="usermodified") public Integer usermodified;
@org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.JSON) @Column(name="attributes") public java.util.Map<String,Object> attributes;
@ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="interactionid",insertable=false,updatable=false) @com.fasterxml.jackson.annotation.JsonIgnore public InteractionservicesRecord interactionidRelation;
@ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="interactiontype",insertable=false,updatable=false) @com.fasterxml.jackson.annotation.JsonIgnore public InteractionservicetypesRecord interactiontypeRelation;
@ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="type",insertable=false,updatable=false) @com.fasterxml.jackson.annotation.JsonIgnore public InteractionservicetypesRecord typeRelation;
}
