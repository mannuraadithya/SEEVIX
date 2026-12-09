
package com.seevix.backend.controller;

import com.seevix.backend.entity.User;
import com.seevix.backend.repository.UserRepository;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/auth")
@CrossOrigin(
    origins = {
        "http://localhost:5500",
        "http://127.0.0.1:5500"
    },
    allowCredentials = "true"
)
public class AuthController {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public AuthController(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder) {

        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    // =========================================
    // REQUEST RECORDS
    // =========================================

    public record RegisterRequest(
        @NotBlank
        @Size(max = 150)
        String fullName,

        @NotBlank
        @Email
        @Size(max = 150)
        String email,

        @NotBlank
        @Pattern(regexp = "^[0-9]{10}$")
        String phone,

        @NotBlank
        @Size(min = 8, max = 72)
        String password
    ) {}

    public record LoginRequest(
        @NotBlank
        @Email
        String email,

        @NotBlank
        String password
    ) {}

    public record AuthorityRequest(
        @NotBlank
        @Size(max = 150)
        String fullName,

        @NotBlank
        @Email
        @Size(max = 150)
        String email,

        @NotBlank
        @Pattern(regexp = "^[0-9]{10}$")
        String phone,

        @NotBlank
        @Size(min = 8, max = 72)
        String password,

        @NotBlank
        @Size(max = 150)
        String department,

        @NotNull
        User.AuthorityLevel authorityLevel
    ) {}

    // =========================================
    // CITIZEN REGISTRATION
    // =========================================

    @PostMapping("/register")
    public ResponseEntity<?> register(
            @Valid @RequestBody RegisterRequest request) {

        String email = request.email().trim().toLowerCase();

        if (userRepository.existsByEmail(email)) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(Map.of(
                    "success", false,
                    "message", "Email is already registered"
                ));
        }

        User user = new User();

        user.setFullName(request.fullName().trim());
        user.setEmail(email);
        user.setPhone(request.phone());

        user.setPassword(
            passwordEncoder.encode(request.password())
        );

        // Public registration always creates CITIZEN accounts.
        user.setRole(User.Role.CITIZEN);

        User savedUser = userRepository.save(user);

        return ResponseEntity.status(HttpStatus.CREATED)
            .body(Map.of(
                "success", true,
                "message", "Citizen account created successfully",
                "userId", savedUser.getId(),
                "fullName", savedUser.getFullName(),
                "email", savedUser.getEmail(),
                "role", savedUser.getRole().name()
            ));
    }

    // =========================================
    // LOGIN
    // =========================================

    @PostMapping("/login")
    public ResponseEntity<?> login(
            @Valid @RequestBody LoginRequest request,
            HttpServletRequest httpRequest) {

        String email = request.email().trim().toLowerCase();

        User user = userRepository.findByEmail(email)
            .orElse(null);

        if (user == null ||
            !passwordEncoder.matches(
                request.password(),
                user.getPassword()
            )) {

            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(Map.of(
                    "success", false,
                    "message", "Invalid email or password"
                ));
        }

        // Prevent session fixation.
        HttpSession existingSession =
            httpRequest.getSession(false);

        if (existingSession != null) {
            httpRequest.changeSessionId();
        }

        HttpSession session = httpRequest.getSession(true);

        session.setAttribute("userId", user.getId());
        session.setAttribute("userName", user.getFullName());
        session.setAttribute("userEmail", user.getEmail());
        session.setAttribute("userRole", user.getRole().name());

        return ResponseEntity.ok(Map.of(
            "success", true,
            "message", "Login successful",
            "userId", user.getId(),
            "fullName", user.getFullName(),
            "email", user.getEmail(),
            "role", user.getRole().name()
        ));
    }

    // =========================================
    // ADMIN CREATES AUTHORITY ACCOUNT
    // =========================================

    @PostMapping("/admin/create-authority")
    public ResponseEntity<?> createAuthority(
            @Valid @RequestBody AuthorityRequest request,
            HttpServletRequest httpRequest) {

        HttpSession session = httpRequest.getSession(false);

        // Verify that a logged-in session exists.
        if (session == null ||
            session.getAttribute("userId") == null) {

            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(Map.of(
                    "success", false,
                    "message", "Administrator login required"
                ));
        }

        // Verify the administrator's actual database role.
        Long adminId = (Long) session.getAttribute("userId");

        User admin = userRepository.findById(adminId)
            .orElse(null);

        if (admin == null ||
            admin.getRole() != User.Role.ADMIN) {

            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .body(Map.of(
                    "success", false,
                    "message", "Only administrators can create authority accounts"
                ));
        }

        String email = request.email().trim().toLowerCase();

        if (userRepository.existsByEmail(email)) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(Map.of(
                    "success", false,
                    "message", "Email is already registered"
                ));
        }

        User authority = new User();

        authority.setFullName(request.fullName().trim());
        authority.setEmail(email);
        authority.setPhone(request.phone());

        authority.setPassword(
            passwordEncoder.encode(request.password())
        );

        authority.setRole(User.Role.AUTHORITY);
        authority.setDepartment(request.department().trim());
        authority.setAuthorityLevel(request.authorityLevel());

        User saved = userRepository.save(authority);

        return ResponseEntity.status(HttpStatus.CREATED)
            .body(Map.of(
                "success", true,
                "message", "Authority account created successfully",
                "userId", saved.getId(),
                "fullName", saved.getFullName(),
                "email", saved.getEmail(),
                "department", saved.getDepartment(),
                "authorityLevel", saved.getAuthorityLevel().name(),
                "role", saved.getRole().name()
            ));
    }

    // =========================================
    // CURRENT LOGGED-IN USER
    // =========================================

    @GetMapping("/me")
    public ResponseEntity<?> currentUser(
            HttpServletRequest request) {

        HttpSession session = request.getSession(false);

        if (session == null ||
            session.getAttribute("userId") == null) {

            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(Map.of(
                    "success", false,
                    "message", "Not logged in"
                ));
        }

        Long userId = (Long) session.getAttribute("userId");

        User user = userRepository.findById(userId)
            .orElse(null);

        if (user == null) {
            session.invalidate();

            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(Map.of(
                    "success", false,
                    "message", "Account not found"
                ));
        }

        Map<String, Object> result = new LinkedHashMap<>();

        result.put("success", true);
        result.put("userId", user.getId());
        result.put("fullName", user.getFullName());
        result.put("email", user.getEmail());
        result.put("role", user.getRole().name());
        result.put("department", user.getDepartment());

        result.put(
            "authorityLevel",
            user.getAuthorityLevel() == null
                ? null
                : user.getAuthorityLevel().name()
        );

        return ResponseEntity.ok(result);
    }

    // =========================================
    // LOGOUT
    // =========================================

    @PostMapping("/logout")
    public ResponseEntity<?> logout(
            HttpServletRequest request) {

        HttpSession session = request.getSession(false);

        if (session != null) {
            session.invalidate();
        }

        return ResponseEntity.ok(Map.of(
            "success", true,
            "message", "Logged out successfully"
        ));
    }
}
