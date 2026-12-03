package com.tasksync.entity;
import com.tasksync.enums.ProjectStatus; import jakarta.persistence.*; import lombok.*; import java.time.*;
@Entity @Table(name="projects") @Getter @Setter @NoArgsConstructor
public class Project { @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id; @Column(name="team_id",nullable=false) private Long teamId; @Column(nullable=false,length=160) private String name; @Column(length=2000) private String description; @Enumerated(EnumType.STRING) @Column(nullable=false,length=20) private ProjectStatus status=ProjectStatus.PLANNED; private LocalDate startDate; private LocalDate deadline; @Column(nullable=false) private Long createdBy; @Column(nullable=false) private Instant createdAt=Instant.now(); }
