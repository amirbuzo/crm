package com.bondcrm.model;
import jakarta.persistence.*;
@Entity @Table(name="dynamicfield")
public class DynamicfieldRecord {
@Id @GeneratedValue(strategy=GenerationType.IDENTITY) @Column(name="id") public Integer id;
@Column(name="fieldkey", length=50) public String fieldkey;
@Column(name="label", length=50) public String label;
@Column(name="length") public Integer length;
@Column(name="required") public Boolean required;
@Column(name="requiredmessage", length=255) public String requiredmessage;
@Column(name="type", length=50) public String type;
@Column(name="entitytype", length=50) public String entitytype;
@Column(name="mask", length=50) public String mask;
@Column(name="regex", length=100) public String regex;
@Column(name="createddate") public java.time.LocalDateTime createddate;
@Column(name="modifieddate") public java.time.LocalDateTime modifieddate;
@Column(name="isactive") public Boolean isactive;
@Column(name="usercreated") public Integer usercreated;
@Column(name="usermodified") public Integer usermodified;
@Version @Column(name="version") public Long version;
@org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.JSON) @Column(name="attributes") public java.util.Map<String,Object> attributes;
}
