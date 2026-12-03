package com.tasksync.repository;
import com.tasksync.entity.User; import org.springframework.data.jpa.repository.JpaRepository; import java.util.*;
public interface UserRepository extends JpaRepository<User,Long> { Optional<User> findByEmailIgnoreCase(String email); boolean existsByEmailIgnoreCase(String email); List<User> findTop20ByNameContainingIgnoreCaseOrEmailContainingIgnoreCase(String name,String email); }
