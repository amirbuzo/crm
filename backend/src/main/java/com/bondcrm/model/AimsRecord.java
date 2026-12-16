package com.bondcrm.model;
import jakarta.persistence.*;
@Entity @Table(name="aims")
public class AimsRecord {
@Id @GeneratedValue(strategy=GenerationType.IDENTITY) @Column(name="id") public Integer id;
@Column(name="aimdescription", length=50) public String aimdescription;
@Column(name="isactive") public Boolean isactive;
@Column(name="createddate") public java.time.LocalDateTime createddate;
@Column(name="modifieddate") public java.time.LocalDateTime modifieddate;
@Version @Column(name="version") public Long version;
@Column(name="usercreated") public Integer usercreated;
@Column(name="usermodified") public Integer usermodified;
@org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.JSON) @Column(name="attributes") public java.util.Map<String,Object> attributes;
}
