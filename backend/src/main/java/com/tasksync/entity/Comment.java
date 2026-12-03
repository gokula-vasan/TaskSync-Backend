package com.tasksync.entity;
import jakarta.persistence.*; import lombok.*; import java.time.Instant;
@Entity @Table(name="comments") @Getter @Setter @NoArgsConstructor
public class Comment { @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id; @Column(name="task_id",nullable=false) private Long taskId; @Column(name="author_id",nullable=false) private Long authorId; @Column(nullable=false,length=4000) private String body; @Column(nullable=false) private Instant createdAt=Instant.now(); @Column(nullable=false) private Instant updatedAt=Instant.now(); @PreUpdate void touch(){updatedAt=Instant.now();} }
