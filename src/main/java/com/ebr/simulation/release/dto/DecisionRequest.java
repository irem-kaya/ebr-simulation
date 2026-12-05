package com.ebr.simulation.release.dto;

/** Password is the re-authentication. Reason is mandatory for reject and optional for release. */
public record DecisionRequest(String password, String reason) {
}