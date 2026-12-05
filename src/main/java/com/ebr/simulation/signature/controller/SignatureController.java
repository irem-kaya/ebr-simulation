package com.ebr.simulation.signature.controller;

import com.ebr.simulation.common.security.SecurityUtils;
import com.ebr.simulation.signature.dto.SignRequest;
import com.ebr.simulation.signature.dto.SignatureResponse;
import com.ebr.simulation.signature.dto.SignatureVerificationResponse;
import com.ebr.simulation.signature.service.SignatureService;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/batches/{batchId}")
public class SignatureController {

    private final SignatureService signatureService;

    public SignatureController(SignatureService signatureService) {
        this.signatureService = signatureService;
    }

    @PostMapping("/signatures")
    public ResponseEntity<SignatureResponse> signBatch(
            @PathVariable UUID batchId, @RequestBody SignRequest request) {
        SignatureResponse response = signatureService.signBatch(batchId, request, SecurityUtils.requireCurrentUser());
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/signatures/verify")
    public SignatureVerificationResponse verifyBatch(@PathVariable UUID batchId) {
        return signatureService.verifyBatch(batchId);
    }

    @PostMapping("/deviations/{deviationId}/signatures")
    public ResponseEntity<SignatureResponse> signDeviation(
            @PathVariable UUID batchId, @PathVariable UUID deviationId, @RequestBody SignRequest request) {
        SignatureResponse response = signatureService.signDeviation(
                batchId, deviationId, request, SecurityUtils.requireCurrentUser());
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/deviations/{deviationId}/signatures/verify")
    public SignatureVerificationResponse verifyDeviation(
            @PathVariable UUID batchId, @PathVariable UUID deviationId) {
        return signatureService.verifyDeviation(batchId, deviationId);
    }
}