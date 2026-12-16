package com.bondcrm.model;
import jakarta.persistence.*;
@Entity @Table(name="userpermission")
public class UserpermissionRecord {
@Id @GeneratedValue(strategy=GenerationType.IDENTITY) @Column(name="id") public Integer id;
@Column(name="userrefid") public Integer userrefid;
@Column(name="rightrefid") public Integer rightrefid;
@Column(name="readright") public Boolean readright;
@Column(name="writeright") public Boolean writeright;
@Column(name="executeright") public Boolean executeright;
@Column(name="createddate") public java.time.LocalDateTime createddate;
@Column(name="modifieddate") public java.time.LocalDateTime modifieddate;
@Column(name="deleted") public Integer deleted;
@Version @Column(name="version") public Long version;
@Column(name="isactive") public Boolean isactive;
@Column(name="usercreated") public Integer usercreated;
@Column(name="usermodified") public Integer usermodified;
@org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.JSON) @Column(name="attributes") public java.util.Map<String,Object> attributes;
@ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="userrefid",insertable=false,updatable=false) @com.fasterxml.jackson.annotation.JsonIgnore public UsersRecord userrefidRelation;
@ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="rightrefid",insertable=false,updatable=false) @com.fasterxml.jackson.annotation.JsonIgnore public UserrightsRecord rightrefidRelation;
}
