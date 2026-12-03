package com.tasksync.entity;
import jakarta.persistence.*; import lombok.*; import java.time.Instant;
@Entity @Table(name="notifications",indexes=@Index(columnList="user_id,read_at"),uniqueConstraints=@UniqueConstraint(columnNames="dedupe_key")) @Getter @Setter @NoArgsConstructor
public class Notification { @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id; @Column(name="user_id",nullable=false) private Long userId; @Column(nullable=false,length=40) private String type; @Column(nullable=false,length=500) private String message; @Column(name="resource_id") private Long resourceId; @Column(name="dedupe_key",length=190) private String dedupeKey; @Column(nullable=false) private Instant createdAt=Instant.now(); @Column(name="read_at") private Instant readAt; }
