package com.truckingsystem.controller;

import com.truckingsystem.pojo.SignUpRequest;
import com.truckingsystem.pojo.SignUpResponse;
import com.truckingsystem.pojo.SignInRequest;
import com.truckingsystem.pojo.SignInResponse;
import com.truckingsystem.service.AuthService;
import jakarta.validation.Valid;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
@Tag(name = "Authentication", description = "Create user accounts and authenticate with Supabase")
public class AuthController {
    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/signup")
    @Operation(summary = "Sign up", description = "Creates a Supabase-authenticated user account.")
    @SecurityRequirements
    public ResponseEntity<SignUpResponse> signUp(@Valid @RequestBody SignUpRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(authService.signUp(request));
    }

    @PostMapping("/signin")
    @Operation(summary = "Sign in", description = "Authenticates a confirmed Supabase user and returns a session.")
    @SecurityRequirements
    public SignInResponse signIn(@Valid @RequestBody SignInRequest request) {
        return authService.signIn(request);
    }
}
