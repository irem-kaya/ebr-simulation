package com.ebr.simulation.release.controller;

import com.ebr.simulation.batch.dto.BatchResponse;
import com.ebr.simulation.common.security.SecurityUtils;
import com.ebr.simulation.release.dto.DecisionRequest;
import com.ebr.simulation.release.service.ReleaseService;
import java.util.UUID;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/batches/{batchId}")
public class ReleaseController {

    private final ReleaseService releaseService;

    public ReleaseController(ReleaseService releaseService) {
        this.releaseService = releaseService;
    }

    @PostMapping("/release")
    public BatchResponse release(@PathVariable UUID batchId, @RequestBody DecisionRequest request) {
        return releaseService.release(batchId, request, SecurityUtils.requireCurrentUser());
    }

    @PostMapping("/reject")
    public BatchResponse reject(@PathVariable UUID batchId, @RequestBody DecisionRequest request) {
        return releaseService.reject(batchId, request, SecurityUtils.requireCurrentUser());
    }
}