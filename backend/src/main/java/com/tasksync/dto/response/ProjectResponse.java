package com.tasksync.dto.response;

import com.tasksync.enums.ProjectStatus;
import java.time.Instant;
import java.time.LocalDate;

public record ProjectResponse(Long id, Long teamId, String name, String description,
                              ProjectStatus status, LocalDate startDate, LocalDate deadline,
                              Integer completionPercentage, Long createdBy, Instant createdAt) { }
