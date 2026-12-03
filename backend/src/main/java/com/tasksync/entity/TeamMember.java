package com.tasksync.entity;
import com.tasksync.enums.TeamRole; import jakarta.persistence.*; import lombok.*; import java.time.Instant;
@Entity @Table(name="team_members",uniqueConstraints=@UniqueConstraint(columnNames={"team_id","user_id"})) @Getter @Setter @NoArgsConstructor
public class TeamMember { @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id; @Column(name="team_id",nullable=false) private Long teamId; @Column(name="user_id",nullable=false) private Long userId; @Enumerated(EnumType.STRING) @Column(nullable=false,length=20) private TeamRole role; @Column(nullable=false) private Instant joinedAt=Instant.now(); }
