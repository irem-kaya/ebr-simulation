package com.ebr.simulation.deviation.controller;

import com.ebr.simulation.common.security.SecurityUtils;
import com.ebr.simulation.deviation.dto.CloseDeviationRequest;
import com.ebr.simulation.deviation.dto.DeviationResponse;
import com.ebr.simulation.deviation.service.DeviationService;
import java.util.List;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/batches/{batchId}/deviations")
public class DeviationController {

    private final DeviationService deviationService;

    public DeviationController(DeviationService deviationService) {
        this.deviationService = deviationService;
    }

    @GetMapping
    public List<DeviationResponse> list(@PathVariable UUID batchId) {
        return deviationService.listForBatch(batchId);
    }

    @PostMapping("/{deviationId}/close")
    public DeviationResponse close(
            @PathVariable UUID batchId,
            @PathVariable UUID deviationId,
            @RequestBody(required = false) CloseDeviationRequest request
    ) {
        return deviationService.close(batchId, deviationId, request, SecurityUtils.requireCurrentUser());
    }
}