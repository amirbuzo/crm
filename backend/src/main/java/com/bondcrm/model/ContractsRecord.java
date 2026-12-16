package com.bondcrm.model;
import jakarta.persistence.*;
@Entity @Table(name="contracts")
public class ContractsRecord {
@Id @GeneratedValue(strategy=GenerationType.IDENTITY) @Column(name="id") public Integer id;
@Column(name="clientid") public Integer clientid;
@Column(name="type") public Integer type;
@Column(name="datestarted") public java.time.LocalDateTime datestarted;
@Column(name="datefinished") public java.time.LocalDateTime datefinished;
@Column(name="status") public Integer status;
@Column(name="contractvalue") public java.math.BigDecimal contractvalue;
@Column(name="currency") public Integer currency;
@Column(name="exchangerate") public Double exchangerate;
@Column(name="information", columnDefinition="text") public String information;
@Column(name="contractdate") public java.time.LocalDateTime contractdate;
@Column(name="clientsign") public Integer clientsign;
@Column(name="companysign") public Integer companysign;
@Column(name="usermodified") public Integer usermodified;
@Column(name="usercreated") public Integer usercreated;
@Column(name="isactive") public Boolean isactive;
@Column(name="createddate") public java.time.LocalDateTime createddate;
@Column(name="modifieddate") public java.time.LocalDateTime modifieddate;
@Version @Column(name="version") public Long version;
@org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.JSON) @Column(name="attributes") public java.util.Map<String,Object> attributes;
@ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="type",insertable=false,updatable=false) @com.fasterxml.jackson.annotation.JsonIgnore public ContracttypesRecord typeRelation;
}
