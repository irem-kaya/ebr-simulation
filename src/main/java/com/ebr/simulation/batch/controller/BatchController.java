package com.ebr.simulation.batch.controller;

import com.ebr.simulation.batch.dto.BatchResponse;
import com.ebr.simulation.batch.dto.BatchSummaryResponse;
import com.ebr.simulation.batch.dto.CompleteStepRequest;
import com.ebr.simulation.batch.dto.CorrectMeasurementRequest;
import com.ebr.simulation.batch.dto.CreateBatchRequest;
import com.ebr.simulation.batch.service.BatchService;
import com.ebr.simulation.common.security.SecurityUtils;
import java.util.List;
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
@RequestMapping("/api/batches")
public class BatchController {

    private final BatchService batchService;

    public BatchController(BatchService batchService) {
        this.batchService = batchService;
    }

    @PostMapping
    public ResponseEntity<BatchResponse> create(@RequestBody CreateBatchRequest request) {
        BatchResponse response = batchService.create(request, SecurityUtils.requireCurrentUser());
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping
    public List<BatchSummaryResponse> list() {
        return batchService.list();
    }

    @GetMapping("/{batchId}")
    public BatchResponse get(@PathVariable UUID batchId) {
        return batchService.getById(batchId);
    }

    @PostMapping("/{batchId}/steps/{stepNumber}/complete")
    public BatchResponse completeStep(
            @PathVariable UUID batchId,
            @PathVariable int stepNumber,
            @RequestBody(required = false) CompleteStepRequest request
    ) {
        return batchService.completeStep(batchId, stepNumber, request, SecurityUtils.requireCurrentUser());
    }

    @PostMapping("/{batchId}/steps/{stepNumber}/measurements/{measurementId}/correct")
    public BatchResponse correctMeasurement(
            @PathVariable UUID batchId,
            @PathVariable int stepNumber,
            @PathVariable UUID measurementId,
            @RequestBody CorrectMeasurementRequest request
    ) {
        return batchService.correctMeasurement(
                batchId, stepNumber, measurementId, request, SecurityUtils.requireCurrentUser());
    }
}