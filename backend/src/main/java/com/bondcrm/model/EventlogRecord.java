package com.bondcrm.model;
import jakarta.persistence.*;
@Entity @Table(name="eventlog")
public class EventlogRecord {
@Id @GeneratedValue(strategy=GenerationType.IDENTITY) @Column(name="id") public Integer id;
@Column(name="log_timestamp") public java.time.LocalDateTime log_timestamp;
@Column(name="log_level", columnDefinition="text") public String log_level;
@Column(name="thread_name", columnDefinition="text") public String thread_name;
@Column(name="class_name", columnDefinition="text") public String class_name;
@Column(name="log_message", columnDefinition="text") public String log_message;
@Column(name="ex_full", columnDefinition="text") public String ex_full;
@Column(name="ex_short", columnDefinition="text") public String ex_short;
@Column(name="ex_class_name", columnDefinition="text") public String ex_class_name;
@Column(name="ex_file_name", columnDefinition="text") public String ex_file_name;
@Column(name="ex_line_number", columnDefinition="text") public String ex_line_number;
@Column(name="ex_method_name", columnDefinition="text") public String ex_method_name;
@Column(name="ex_message", columnDefinition="text") public String ex_message;
@Column(name="ex_localized_message", columnDefinition="text") public String ex_localized_message;
@Column(name="user_id", columnDefinition="text") public String user_id;
@Column(name="username", columnDefinition="text") public String username;
@Column(name="objecttype", columnDefinition="text") public String objecttype;
@Column(name="action", columnDefinition="text") public String action;
@Column(name="appid", columnDefinition="text") public String appid;
@Column(name="usersession", columnDefinition="text") public String usersession;
@Column(name="event", columnDefinition="text") public String event;
@Column(name="objectid", columnDefinition="text") public String objectid;
@Column(name="moduleid", columnDefinition="text") public String moduleid;
@Column(name="resultid", columnDefinition="text") public String resultid;
}
