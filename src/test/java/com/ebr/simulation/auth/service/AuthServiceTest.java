package com.ebr.simulation.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ebr.simulation.audit.service.AuditService;
import com.ebr.simulation.auth.dto.LoginRequest;
import com.ebr.simulation.auth.dto.LoginResponse;
import com.ebr.simulation.auth.entity.Role;
import com.ebr.simulation.auth.entity.RoleName;
import com.ebr.simulation.auth.entity.User;
import com.ebr.simulation.auth.repository.UserRepository;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private JwtService jwtService;
    @Mock
    private AuditService auditService;

    private AuthService authService;
    private User operator;

    @BeforeEach
    void setUp() {
        authService = new AuthService(userRepository, passwordEncoder, jwtService, auditService);
        operator = new User(
                UUID.randomUUID(),
                "operator1",
                "hashed",
                "Operator One",
                true,
                UUID.randomUUID(),
                Instant.parse("2026-01-01T00:00:00Z")
        );
        operator.addRole(new Role(RoleName.OPERATOR));
    }

    @Test
    void loginReturnsTokenAndWritesAuditEntry() {
        when(userRepository.findByUsername("operator1")).thenReturn(Optional.of(operator));
        when(passwordEncoder.matches("Demo123!", "hashed")).thenReturn(true);
        when(jwtService.generateToken(operator)).thenReturn("jwt-token");

        LoginResponse response = authService.login(new LoginRequest("operator1", "Demo123!"));

        assertThat(response.accessToken()).isEqualTo("jwt-token");
        assertThat(response.username()).isEqualTo("operator1");
        assertThat(response.roles()).containsExactly("OPERATOR");
        verify(auditService).record(
                eq(operator.getId()),
                eq("LOGIN"),
                eq("USER"),
                eq(operator.getId()),
                isNull(),
                eq("operator1"),
                eq("Successful login")
        );
    }

    @Test
    void loginRejectsUnknownUser() {
        when(userRepository.findByUsername("nobody")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authService.login(new LoginRequest("nobody", "Demo123!")))
                .isInstanceOf(BadCredentialsException.class);
    }

    @Test
    void loginRejectsWrongPassword() {
        when(userRepository.findByUsername("operator1")).thenReturn(Optional.of(operator));
        when(passwordEncoder.matches(any(), any())).thenReturn(false);

        assertThatThrownBy(() -> authService.login(new LoginRequest("operator1", "wrong")))
                .isInstanceOf(BadCredentialsException.class);
    }
}
