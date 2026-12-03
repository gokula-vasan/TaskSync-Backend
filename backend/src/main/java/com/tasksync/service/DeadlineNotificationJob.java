package com.tasksync.service;

import com.tasksync.entity.Project;
import com.tasksync.entity.Task;
import com.tasksync.repository.ProjectRepository;
import com.tasksync.repository.TaskAssigneeRepository;
import com.tasksync.repository.TaskRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import com.tasksync.enums.TaskStatus;
import java.time.ZoneOffset;

@Component
@RequiredArgsConstructor
public class DeadlineNotificationJob {
    private final TaskRepository tasks;
    private final TaskAssigneeRepository assignees;
    private final ProjectRepository projects;
    private final NotificationService notifications;

    @Scheduled(cron = "0 0 8 * * *", zone = "UTC")
    @Transactional
    public void notifyDueToday() {
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        for (Task task : tasks.findByDueDate(today)) {
            if (task.getStatus() == TaskStatus.COMPLETED) continue;
            Project project = projects.findById(task.getProjectId()).orElse(null);
            if (project == null) continue;
            assignees.findByTaskId(task.getId()).forEach(assignee ->
                    notifications.create(assignee.getUserId(), "DEADLINE",
                            "Task is due today: " + task.getTitle(), task.getId(), project.getId(),
                            "deadline:" + today + ":" + task.getId() + ":" + assignee.getUserId()));
        }
    }
}
