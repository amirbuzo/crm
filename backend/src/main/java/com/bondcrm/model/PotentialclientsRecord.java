package com.bondcrm.model;
import jakarta.persistence.*;
@Entity @Table(name="potentialclients")
public class PotentialclientsRecord {
@Id @GeneratedValue(strategy=GenerationType.IDENTITY) @Column(name="id") public Integer id;
@Column(name="name", length=50) public String name;
@Column(name="phone", length=50) public String phone;
@Column(name="mobilephone", length=50) public String mobilephone;
@Column(name="priority") public Integer priority;
@Column(name="address", length=100) public String address;
@Column(name="email", length=70) public String email;
@Column(name="information", length=1000) public String information;
@Column(name="status") public Integer status;
@Column(name="isactive") public Boolean isactive;
@Column(name="createddate") public java.time.LocalDateTime createddate;
@Column(name="modifieddate") public java.time.LocalDateTime modifieddate;
@Version @Column(name="version") public Long version;
@Column(name="usercreated") public Integer usercreated;
@Column(name="usermodified") public Integer usermodified;
@org.hibernate.annotations.JdbcTypeCode(org.hibernate.type.SqlTypes.JSON) @Column(name="attributes") public java.util.Map<String,Object> attributes;
}
