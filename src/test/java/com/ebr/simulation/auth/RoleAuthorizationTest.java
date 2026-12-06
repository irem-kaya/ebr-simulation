package com.ebr.simulation.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

import jakarta.servlet.ServletException;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * Checks the URL rules in SecurityConfig. A wrong role must get 403 before any controller code runs.
 * For allowed roles the request only has to pass the security filter: the controller may still answer
 * 400, 401, 404 or similar because the test principal is not a real application user.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
@ActiveProfiles("test")
class RoleAuthorizationTest {

    private static final String ID = "00000000-0000-0000-0000-000000000001";

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired
    private MockMvc mockMvc;

    @ParameterizedTest(name = "{2} must not call {0} {1}")
    @CsvSource({
            "POST, /api/recipes, OPERATOR",
            "PUT, /api/recipes/{id}, OPERATOR",
            "POST, /api/recipes/{id}/approve, OPERATOR",
            "POST, /api/recipes/{id}/approve, SUPERVISOR",
            "POST, /api/batches, OPERATOR",
            "POST, /api/batches, QA",
            "POST, /api/batches/{id}/steps/1/complete, QA",
            "POST, /api/batches/{id}/deviations/{did}/close, OPERATOR",
            "POST, /api/batches/{id}/deviations/{did}/close, SUPERVISOR",
            "POST, /api/batches/{id}/release, OPERATOR",
            "POST, /api/batches/{id}/release, SUPERVISOR",
            "POST, /api/batches/{id}/reject, OPERATOR",
            "POST, /api/batches/{id}/reject, SUPERVISOR"
    })
    void wrongRoleIsForbidden(String method, String path, String role) throws Exception {
        assertThat(statusFor(method, path, role)).isEqualTo(403);
    }

    @ParameterizedTest(name = "{2} may call {0} {1}")
    @CsvSource({
            "GET, /api/recipes, OPERATOR",
            "POST, /api/recipes, SUPERVISOR",
            "POST, /api/recipes, QA",
            "POST, /api/recipes/{id}/approve, QA",
            "POST, /api/batches, SUPERVISOR",
            "POST, /api/batches/{id}/steps/1/complete, OPERATOR",
            "POST, /api/batches/{id}/deviations/{did}/close, QA",
            "POST, /api/batches/{id}/release, QA",
            "POST, /api/batches/{id}/reject, QA"
    })
    void allowedRoleIsNotForbidden(String method, String path, String role) throws Exception {
        assertThat(statusFor(method, path, role)).isNotEqualTo(403);
    }

    @ParameterizedTest(name = "anonymous must not call {0} {1}")
    @CsvSource({
            "GET, /api/recipes",
            "POST, /api/batches",
            "POST, /api/batches/{id}/release"
    })
    void anonymousRequestIsRejected(String method, String path) throws Exception {
        assertThat(statusFor(method, path, null)).isIn(401, 403);
    }

    private int statusFor(String method, String path, String role) throws Exception {
        MockHttpServletRequestBuilder builder = request(HttpMethod.valueOf(method),
                path.replace("{id}", ID).replace("{did}", ID))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}");
        if (role != null) {
            builder = builder.with(user("test-" + role.toLowerCase()).roles(role));
        }
        try {
            return mockMvc.perform(builder).andReturn().getResponse().getStatus();
        } catch (ServletException e) {
            // The request passed the security filter and failed later inside the controller.
            return 500;
        }
    }
}