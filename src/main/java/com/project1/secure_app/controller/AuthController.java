package com.project1.secure_app.controller;

import com.project1.secure_app.dto.*;
import com.project1.secure_app.model.User;
import com.project1.secure_app.repository.UserRepository;
import com.project1.secure_app.security.JwtUtil;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.*;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthenticationManager authManager;
    private final UserRepository userRepository;
    private final JwtUtil jwtUtil;
    private final PasswordEncoder passwordEncoder;

    public AuthController(AuthenticationManager authManager,
                          UserRepository userRepository,
                          JwtUtil jwtUtil,
                          PasswordEncoder passwordEncoder) {
        this.authManager = authManager;
        this.userRepository = userRepository;
        this.jwtUtil = jwtUtil;
        this.passwordEncoder = passwordEncoder;
    }

    @PostMapping("/register")
    public ResponseEntity<?> register(@Valid @RequestBody RegisterRequest req) {
        if (userRepository.existsByUsername(req.username()))
            return ResponseEntity.badRequest()
                .body(Map.of("error", "Username already taken."));

        User user = new User();
        user.setUsername(req.username());
        // hashing password
        user.setPasswordHash(passwordEncoder.encode(req.password()));
        user.setRole("USER");
        userRepository.save(user);

        return ResponseEntity.ok(Map.of("message", "Registered successfully."));
    }

    @PostMapping("/login")
    public ResponseEntity<?> login(@Valid @RequestBody LoginRequest req) {
        try {
            authManager.authenticate(
                new UsernamePasswordAuthenticationToken(
                    req.username(), req.password()
                )
            );
            String token = jwtUtil.generateToken(req.username());
            return ResponseEntity.ok(Map.of("token", token));

        } catch (AuthenticationException e) {
            // ✅ Generic message — never reveal if username exists or not
            return ResponseEntity.status(401)
                .body(Map.of("error", "Invalid credentials."));
        }
    }

    // ✅ Protected endpoint — requires valid JWT token
    @GetMapping("/secure-data")
    public ResponseEntity<?> secureData() {
        return ResponseEntity.ok(Map.of("data", "This is protected data."));
    }
}