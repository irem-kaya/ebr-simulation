package com.ebr.simulation.auth.dto;

import java.util.List;
import java.util.UUID;

public record LoginResponse(
        String accessToken,
        UUID userId,
        String username,
        List<String> roles
) {
}
