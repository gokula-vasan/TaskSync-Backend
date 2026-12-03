package com.tasksync.entity;
import jakarta.persistence.*; import lombok.*; import java.time.Instant;
@Entity @Table(name="teams") @Getter @Setter @NoArgsConstructor
public class Team { @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id; @Column(nullable=false,length=120) private String name; @Column(length=1000) private String description; @Column(nullable=false) private Long createdBy; @Column(nullable=false) private Instant createdAt=Instant.now(); }
