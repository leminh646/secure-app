package com.project1.secure_app.repository;

import com.project1.secure_app.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

// ✅ JPA auto-generates parameterized queries — prevents SQL injection
public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByUsername(String username);
    boolean existsByUsername(String username);
}