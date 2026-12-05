package com.ebr.simulation.signature.dto;

import com.ebr.simulation.signature.entity.SignableType;
import java.util.List;
import java.util.UUID;

/** intact is true when every signature's hash equals the hash of the record as it is now. */
public record SignatureVerificationResponse(
        SignableType entityType,
        UUID entityId,
        String currentHash,
        boolean intact,
        List<Entry> signatures
) {
    public record Entry(SignatureResponse signature, boolean hashMatches) {
    }
}