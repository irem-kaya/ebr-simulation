package com.ebr.simulation.signature.dto;

import com.ebr.simulation.signature.entity.SignatureMeaning;

/** The password is the re-authentication required at signing time. It is never stored or logged. */
public record SignRequest(SignatureMeaning meaning, String password, String comment) {
}