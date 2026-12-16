package com.bondcrm.model;
import jakarta.persistence.*;
@Entity @Table(name="currency")
public class CurrencyRecord {
@Id @GeneratedValue(strategy=GenerationType.IDENTITY) @Column(name="id") public Integer id;
@Column(name="code", length=50) public String code;
@Column(name="description", length=200) public String description;
@Column(name="userid") public Integer userid;
@Column(name="isdefault") public Integer isdefault;
@Column(name="createddate") public java.time.LocalDateTime createddate;
@Column(name="modifieddate") public java.time.LocalDateTime modifieddate;
@Column(name="deleted") public Integer deleted;
@Version @Column(name="version") public Long version;
@Column(name="isactive") public Boolean isactive;
@Column(name="usercreated") public Integer usercreated;
@Column(name="usermodified") public Integer usermodified;
@org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.JSON) @Column(name="attributes") public java.util.Map<String,Object> attributes;
}
