package com.tasksync.entity;
import jakarta.persistence.*; import lombok.*;
@Entity @Table(name="task_assignees",uniqueConstraints=@UniqueConstraint(columnNames={"task_id","user_id"})) @Getter @Setter @NoArgsConstructor
public class TaskAssignee { @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id; @Column(name="task_id",nullable=false) private Long taskId; @Column(name="user_id",nullable=false) private Long userId; public TaskAssignee(Long taskId,Long userId){this.taskId=taskId;this.userId=userId;} }
