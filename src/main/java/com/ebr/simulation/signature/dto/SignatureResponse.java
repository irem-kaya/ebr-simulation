package com.ebr.simulation.signature.dto;

import com.ebr.simulation.signature.entity.SignableType;
import com.ebr.simulation.signature.entity.Signature;
import com.ebr.simulation.signature.entity.SignatureMeaning;
import java.time.Instant;
import java.util.UUID;

public record SignatureResponse(
        UUID id,
        SignableType entityType,
        UUID entityId,
        SignatureMeaning meaning,
        UUID userId,
        String signerUsername,
        String signerFullName,
        Instant signedAt,
        String contentHash,
        String comment
) {
    public static SignatureResponse from(Signature s) {
        return new SignatureResponse(
                s.getId(), s.getEntityType(), s.getEntityId(), s.getMeaning(), s.getUserId(),
                s.getSignerUsername(), s.getSignerFullName(), s.getSignedAt(), s.getContentHash(), s.getComment());
    }
}