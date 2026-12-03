package com.tasksync.controller;
import com.tasksync.dto.response.ApiResponse; import com.tasksync.entity.User; import com.tasksync.exception.ApiException; import com.tasksync.repository.UserRepository; import jakarta.validation.Valid; import jakarta.validation.constraints.*; import lombok.RequiredArgsConstructor; import org.springframework.http.*; import org.springframework.security.core.annotation.AuthenticationPrincipal; import org.springframework.web.bind.annotation.*; import java.util.*;
@RestController @RequestMapping("/api/users") @RequiredArgsConstructor
public class UserController {
 private final UserRepository users;
 public record ProfileInput(@NotBlank @Size(max=100) String name){} public record UserView(Long id,String name,String email){}
 @GetMapping("/search") ApiResponse<List<UserView>> search(@RequestParam @NotBlank @Size(max=100) String q,@AuthenticationPrincipal Long uid){return ApiResponse.ok("Users",users.findTop20ByNameContainingIgnoreCaseOrEmailContainingIgnoreCase(q,q).stream().filter(u->!u.getId().equals(uid)).map(u->new UserView(u.getId(),u.getName(),u.getEmail())).toList());}
 @PutMapping("/me") ApiResponse<UserView> update(@AuthenticationPrincipal Long uid,@Valid @RequestBody ProfileInput input){User u=users.findById(uid).orElseThrow(()->new ApiException(HttpStatus.NOT_FOUND,"NOT_FOUND","User not found"));u.setName(input.name());u=users.save(u);return ApiResponse.ok("Profile updated",new UserView(u.getId(),u.getName(),u.getEmail()));}
}
