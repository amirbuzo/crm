package com.bondcrm.model;
import jakarta.persistence.*;
@Entity @Table(name="requests")
public class RequestsRecord {
@Id @GeneratedValue(strategy=GenerationType.IDENTITY) @Column(name="id") public Integer id;
@Column(name="clientcontactid") public Integer clientcontactid;
@Column(name="userid") public Integer userid;
@Column(name="claimid") public Integer claimid;
@Column(name="status") public Integer status;
@Column(name="priority") public Integer priority;
@Column(name="description", columnDefinition="text") public String description;
@Column(name="isactive") public Boolean isactive;
@Column(name="createddate") public java.time.LocalDateTime createddate;
@Column(name="modifieddate") public java.time.LocalDateTime modifieddate;
@Version @Column(name="version") public Long version;
@Column(name="usercreated") public Integer usercreated;
@Column(name="usermodified") public Integer usermodified;
@org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.JSON) @Column(name="attributes") public java.util.Map<String,Object> attributes;
@ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="claimid",insertable=false,updatable=false) @com.fasterxml.jackson.annotation.JsonIgnore public ClaimsRecord claimidRelation;
@ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="priority",insertable=false,updatable=false) @com.fasterxml.jackson.annotation.JsonIgnore public PrioritiesRecord priorityRelation;
}
