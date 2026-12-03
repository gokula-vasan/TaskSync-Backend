package com.tasksync.controller;
import com.tasksync.dto.response.ApiResponse; import com.tasksync.entity.Notification; import com.tasksync.exception.ApiException; import com.tasksync.repository.NotificationRepository; import lombok.RequiredArgsConstructor; import org.springframework.http.*; import org.springframework.security.core.annotation.AuthenticationPrincipal; import org.springframework.web.bind.annotation.*; import java.time.Instant; import java.util.*;
@RestController @RequestMapping("/api/notifications") @RequiredArgsConstructor
public class NotificationController {
 private final NotificationRepository repository;
 public record NotificationView(Long id, String type, String message, Long resourceId, java.time.Instant createdAt, java.time.Instant readAt) { }
 private NotificationView view(Notification n){return new NotificationView(n.getId(),n.getType(),n.getMessage(),n.getResourceId(),n.getCreatedAt(),n.getReadAt());}
 @GetMapping ApiResponse<List<NotificationView>> list(@AuthenticationPrincipal Long uid){return ApiResponse.ok("Notifications",repository.findByUserIdOrderByCreatedAtDesc(uid).stream().map(this::view).toList());}
 @GetMapping("/unread-count") ApiResponse<Map<String,Long>> count(@AuthenticationPrincipal Long uid){return ApiResponse.ok("Unread count",Map.of("count",repository.countByUserIdAndReadAtIsNull(uid)));}
 @PatchMapping("/{id}/read") ApiResponse<NotificationView> read(@PathVariable Long id,@AuthenticationPrincipal Long uid){Notification n=repository.findByIdAndUserId(id,uid).orElseThrow(()->new ApiException(HttpStatus.NOT_FOUND,"NOT_FOUND","Notification not found"));if(n.getReadAt()==null)n.setReadAt(Instant.now());return ApiResponse.ok("Notification marked read",view(repository.save(n)));}
 @PatchMapping("/read-all") ApiResponse<Map<String,Integer>> readAll(@AuthenticationPrincipal Long uid){List<Notification> ns=repository.findByUserIdAndReadAtIsNull(uid);ns.forEach(n->n.setReadAt(Instant.now()));repository.saveAll(ns);return ApiResponse.ok("Notifications marked read",Map.of("updated",ns.size()));}
}
