package com.medipulse.controller;

import com.medipulse.dto.AuthDtos.LoginRequest;
import com.medipulse.dto.AuthDtos.LoginResponse;
import com.medipulse.security.JwtService;
import jakarta.validation.Valid;
import java.util.Map;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private static final Map<String, DemoUser> DEMO_USERS = Map.of(
        "tech1", new DemoUser("tech123", "TECH"),
        "doctor1", new DemoUser("doc123", "DOCTOR"),
        "patient1", new DemoUser("pat123", "PATIENT")
    );

    private final JwtService jwtService;

    public AuthController(JwtService jwtService) {
        this.jwtService = jwtService;
    }

    @PostMapping("/login")
    public LoginResponse login(@Valid @RequestBody LoginRequest request) {
        DemoUser user = DEMO_USERS.get(request.username());
        if (user == null || !user.password().equals(request.password())) {
            throw new BadCredentialsException("Invalid username or password");
        }
        String token = jwtService.generateToken(request.username(), user.role());
        return new LoginResponse(token, user.role(), jwtService.getExpirationSeconds());
    }

    private record DemoUser(String password, String role) {}
}
