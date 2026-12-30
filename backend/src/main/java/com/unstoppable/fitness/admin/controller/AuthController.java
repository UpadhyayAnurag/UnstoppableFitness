package com.unstoppable.fitness.admin.controller;

import com.unstoppable.fitness.admin.model.User;
import com.unstoppable.fitness.admin.model.dto.AuthResponse;
import com.unstoppable.fitness.admin.model.dto.PasswordDtos.ChangePasswordRequest;
import com.unstoppable.fitness.admin.model.dto.PasswordDtos.ForgotPasswordRequest;
import com.unstoppable.fitness.admin.model.dto.PasswordDtos.ForgotPasswordResponse;
import com.unstoppable.fitness.admin.model.dto.UserSummary;
import com.unstoppable.fitness.admin.service.CurrentUserProvider;
import com.unstoppable.fitness.admin.service.JwtService;
import com.unstoppable.fitness.admin.service.PasswordService;
import com.unstoppable.fitness.admin.service.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final UserService userService;
    private final PasswordService passwordService;
    private final CurrentUserProvider currentUserProvider;

    @PostMapping("/register")
    public ResponseEntity<AuthResponse> register() {
        AuthResponse authResponse = new AuthResponse(System.currentTimeMillis(), null,
                "User Registered Successfully",
                HttpStatus.CREATED);
        return ResponseEntity.ok(authResponse);
    }

    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(@RequestBody User user) {
        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(user.getEmail(), user.getPassword())
        );
        if (authentication.isAuthenticated()) {
            SecurityContextHolder.getContext().setAuthentication(authentication);
            String token = jwtService.generateToken(user.getEmail());
            long now = System.currentTimeMillis();
            long expiresAt = jwtService.extractExpiration(token).getTime();
            UserSummary summary = userService.findByEmail(user.getEmail())
                    .map(UserSummary::from)
                    .orElse(null);
            return ResponseEntity.ok(new AuthResponse(
                    now,
                    token,
                    "User logged in Successfully",
                    HttpStatus.OK,
                    summary,
                    expiresAt
            ));
        }
        return new ResponseEntity<>(HttpStatus.UNAUTHORIZED);
    }

    @PostMapping("/forgot-password")
    public ResponseEntity<ForgotPasswordResponse> forgotPassword(@Valid @RequestBody ForgotPasswordRequest req) {
        return ResponseEntity.ok(passwordService.requestReset(req));
    }

    @PostMapping("/change-password")
    public ResponseEntity<UserSummary> changePassword(@Valid @RequestBody ChangePasswordRequest req) {
        User current = currentUserProvider.currentUser();
        return ResponseEntity.ok(passwordService.changeOwnPassword(current, req));
    }
}
