package com.tasksync.controller;
import com.tasksync.dto.response.ApiResponse; import com.tasksync.entity.User; import com.tasksync.exception.ApiException; import com.tasksync.repository.UserRepository; import com.tasksync.security.JwtService; import jakarta.validation.Valid; import jakarta.validation.constraints.*; import lombok.RequiredArgsConstructor; import org.springframework.http.*; import org.springframework.security.crypto.password.PasswordEncoder; import org.springframework.web.bind.annotation.*;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
@RestController @RequestMapping("/api/auth") @RequiredArgsConstructor
@SecurityRequirements
public class AuthController {
 private final UserRepository users; private final PasswordEncoder encoder; private final JwtService jwt;
 public record Register(@NotBlank @Size(max=100) String name,@NotBlank @Email String email,@NotBlank @Size(min=8,max=72) String password){}
 public record Login(@NotBlank @Email String email,@NotBlank String password){}
 public record PublicUser(Long id,String name,String email){}
 public record LoginData(String accessToken,String tokenType,long expiresIn,PublicUser user){}
 @PostMapping("/register") ResponseEntity<ApiResponse<PublicUser>> register(@Valid @RequestBody Register r){if(users.existsByEmailIgnoreCase(r.email()))throw new ApiException(HttpStatus.CONFLICT,"CONFLICT","Email is already registered");User u=new User();u.setName(r.name());u.setEmail(r.email().trim().toLowerCase());u.setPasswordHash(encoder.encode(r.password()));u=users.save(u);return ResponseEntity.status(201).body(ApiResponse.ok("User registered",new PublicUser(u.getId(),u.getName(),u.getEmail())));}
 @PostMapping("/login") ResponseEntity<ApiResponse<LoginData>> login(@Valid @RequestBody Login r){User u=users.findByEmailIgnoreCase(r.email()).orElse(null);if(u==null||!encoder.matches(r.password(),u.getPasswordHash()))throw new ApiException(HttpStatus.UNAUTHORIZED,"UNAUTHORIZED","Invalid email or password");return ResponseEntity.ok(ApiResponse.ok("Login successful",new LoginData(jwt.issue(u.getEmail()),"Bearer",jwt.expiresIn(),new PublicUser(u.getId(),u.getName(),u.getEmail()))));}
 @GetMapping("/me") ApiResponse<PublicUser> me(@org.springframework.security.core.annotation.AuthenticationPrincipal Long id){User u=users.findById(id).orElseThrow();return ApiResponse.ok("Current user",new PublicUser(u.getId(),u.getName(),u.getEmail()));}
}
