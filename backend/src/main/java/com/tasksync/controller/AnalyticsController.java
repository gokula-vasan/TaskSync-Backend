package com.tasksync.controller;

import com.tasksync.dto.response.ApiResponse;
import com.tasksync.entity.Task;
import com.tasksync.enums.TaskPriority;
import com.tasksync.enums.TaskStatus;
import com.tasksync.exception.ApiException;
import com.tasksync.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class AnalyticsController {
    private final TeamMemberRepository memberships;
    private final ProjectRepository projects;
    private final TaskRepository tasks;
    private final TaskAssigneeRepository assignees;
    private final UserRepository users;

    public record MemberWorkload(Long userId, String name, long assignedTasks, long overdueTasks) { }

    @GetMapping("/dashboard")
    public ApiResponse<Map<String, Object>> dashboard(@AuthenticationPrincipal Long userId) {
        Set<Long> teamIds = memberships.findByUserId(userId).stream()
                .map(membership -> membership.getTeamId()).collect(Collectors.toSet());
        List<com.tasksync.entity.Project> visibleProjects = teamIds.stream()
                .flatMap(teamId -> projects.findByTeamId(teamId).stream()).toList();
        List<Long> projectIds = visibleProjects.stream().map(p -> p.getId()).toList();
        List<Task> visibleTasks = projectIds.isEmpty() ? List.of() : tasks.findByProjectIdIn(projectIds);
        LocalDate today = LocalDate.now();
        long completed = visibleTasks.stream().filter(t -> t.getStatus() == TaskStatus.COMPLETED).count();
        long inProgress = visibleTasks.stream().filter(t -> t.getStatus() == TaskStatus.IN_PROGRESS).count();
        long overdue = visibleTasks.stream().filter(t -> t.getDueDate() != null && t.getDueDate().isBefore(today)
                && t.getStatus() != TaskStatus.COMPLETED).count();
        Map<String, Long> byStatus = countsByStatus(visibleTasks);
        Map<String, Long> byPriority = countsByPriority(visibleTasks);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("totalTeams", teamIds.size());
        data.put("totalProjects", visibleProjects.size());
        data.put("totalTasks", visibleTasks.size());
        data.put("completedTasks", completed);
        data.put("pendingTasks", visibleTasks.size() - completed);
        data.put("inProgressTasks", inProgress);
        data.put("overdueTasks", overdue);
        data.put("tasksByStatus", byStatus);
        data.put("tasksByPriority", byPriority);
        data.put("memberWorkload", workload(teamIds, visibleTasks, today));
        return ApiResponse.ok("Dashboard", data);
    }

    @GetMapping("/projects/{projectId}/analytics")
    public ApiResponse<Map<String, Object>> projectAnalytics(@PathVariable Long projectId,
                                                               @AuthenticationPrincipal Long userId) {
        var project = projects.findById(projectId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "NOT_FOUND", "Project not found"));
        if (!memberships.existsByTeamIdAndUserId(project.getTeamId(), userId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", "Team membership required");
        }
        List<Task> projectTasks = tasks.findByProjectId(projectId);
        long done = projectTasks.stream().filter(t -> t.getStatus() == TaskStatus.COMPLETED).count();
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("projectId", projectId);
        data.put("totalTasks", projectTasks.size());
        data.put("completedTasks", done);
        data.put("completionPercentage", projectTasks.isEmpty() ? 0 : Math.round(done * 100.0 / projectTasks.size()));
        data.put("tasksByStatus", countsByStatus(projectTasks));
        data.put("tasksByPriority", countsByPriority(projectTasks));
        return ApiResponse.ok("Project analytics", data);
    }

    private Map<String, Long> countsByStatus(List<Task> taskList) {
        Map<String, Long> values = new LinkedHashMap<>();
        Arrays.stream(TaskStatus.values()).forEach(status -> values.put(status.name(), 0L));
        taskList.forEach(task -> values.compute(task.getStatus().name(), (key, count) -> count + 1));
        return values;
    }

    private Map<String, Long> countsByPriority(List<Task> taskList) {
        Map<String, Long> values = new LinkedHashMap<>();
        Arrays.stream(TaskPriority.values()).forEach(priority -> values.put(priority.name(), 0L));
        taskList.forEach(task -> values.compute(task.getPriority().name(), (key, count) -> count + 1));
        return values;
    }

    private List<MemberWorkload> workload(Set<Long> teamIds, List<Task> visibleTasks, LocalDate today) {
        Set<Long> memberIds = new HashSet<>();
        teamIds.forEach(teamId -> memberships.findByTeamId(teamId).forEach(m -> memberIds.add(m.getUserId())));
        return memberIds.stream().map(id -> {
            List<Long> assignedTaskIds = assignees.findByUserId(id).stream().map(a -> a.getTaskId()).toList();
            List<Task> assigned = visibleTasks.stream().filter(t -> assignedTaskIds.contains(t.getId())).toList();
            String name = users.findById(id).map(u -> u.getName()).orElse("Unknown");
            long late = assigned.stream().filter(t -> t.getDueDate() != null && t.getDueDate().isBefore(today)
                    && t.getStatus() != TaskStatus.COMPLETED).count();
            return new MemberWorkload(id, name, assigned.size(), late);
        }).toList();
    }
}
