package com.bondcrm.model;
import jakarta.persistence.*;
@Entity @Table(name="cities")
public class CitiesRecord {
@Id @GeneratedValue(strategy=GenerationType.IDENTITY) @Column(name="id") public Integer id;
@Column(name="description", length=200) public String description;
@Column(name="stateid") public Integer stateid;
@Column(name="isactive") public Boolean isactive;
@Column(name="createddate") public java.time.LocalDateTime createddate;
@Column(name="modifieddate") public java.time.LocalDateTime modifieddate;
@Version @Column(name="version") public Long version;
@Column(name="usercreated") public Integer usercreated;
@Column(name="usermodified") public Integer usermodified;
@org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.JSON) @Column(name="attributes") public java.util.Map<String,Object> attributes;
@ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="stateid",insertable=false,updatable=false) @com.fasterxml.jackson.annotation.JsonIgnore public StatesRecord stateidRelation;
}
