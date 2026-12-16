package com.bondcrm.model;
import jakarta.persistence.*;
@Entity @Table(name="userentitypermission")
public class UserentitypermissionRecord {
@Column(name="resource",length=50) public String resource;
@Column(name="readright") public Boolean readright=true;
@Column(name="writeright") public Boolean writeright=true;
@Id @GeneratedValue(strategy=GenerationType.IDENTITY) @Column(name="id") public Integer id;
@Column(name="userrefid") public Integer userrefid;
@Column(name="entitytype") public Integer entitytype;
@Column(name="entityid") public Integer entityid;
@Column(name="userid") public Integer userid;
@Column(name="createddate") public java.time.LocalDateTime createddate;
@Column(name="modifieddate") public java.time.LocalDateTime modifieddate;
@Column(name="deleted") public Integer deleted;
@Version @Column(name="version") public Long version;
@Column(name="isactive") public Boolean isactive;
@Column(name="usercreated") public Integer usercreated;
@Column(name="usermodified") public Integer usermodified;
@org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.JSON) @Column(name="attributes") public java.util.Map<String,Object> attributes;
}
