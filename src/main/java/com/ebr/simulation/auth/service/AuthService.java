package com.ebr.simulation.auth.service;

import com.ebr.simulation.audit.service.AuditService;
import com.ebr.simulation.auth.dto.LoginRequest;
import com.ebr.simulation.auth.dto.LoginResponse;
import com.ebr.simulation.auth.entity.User;
import com.ebr.simulation.auth.repository.UserRepository;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final AuditService auditService;

    public AuthService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            AuditService auditService
    ) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.auditService = auditService;
    }

    @Transactional
    public LoginResponse login(LoginRequest request) {
        User user = userRepository.findByUsername(request.username())
                .orElseThrow(() -> new BadCredentialsException("Invalid credentials"));
        if (!user.isEnabled() || !passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new BadCredentialsException("Invalid credentials");
        }
        String token = jwtService.generateToken(user);
        auditService.record(
                user.getId(),
                "LOGIN",
                "USER",
                user.getId(),
                null,
                user.getUsername(),
                "Successful login"
        );
        return new LoginResponse(
                token,
                user.getId(),
                user.getUsername(),
                user.getRoles().stream().map(role -> role.getName().name()).toList()
        );
    }
}
