package com.ebr.simulation.common.security;

import java.util.UUID;

public record CurrentUser(UUID id, String username) {
}
