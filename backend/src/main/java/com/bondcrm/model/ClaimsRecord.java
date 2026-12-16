package com.bondcrm.model;
import jakarta.persistence.*;
@Entity @Table(name="claims")
public class ClaimsRecord {
@Id @GeneratedValue(strategy=GenerationType.IDENTITY) @Column(name="id") public Integer id;
@Column(name="claimdescription", length=50) public String claimdescription;
@Column(name="isactive") public Boolean isactive;
@Column(name="modifieddate") public java.time.LocalDateTime modifieddate;
@Column(name="createddate") public java.time.LocalDateTime createddate;
@Version @Column(name="version") public Long version;
@Column(name="usercreated") public Integer usercreated;
@Column(name="usermodified") public Integer usermodified;
@org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.JSON) @Column(name="attributes") public java.util.Map<String,Object> attributes;
}
