package com.truckingsystem.controller;

import com.truckingsystem.entity.Load;
import com.truckingsystem.pojo.ChangeLoadStatusRequest;
import com.truckingsystem.pojo.CreateLoadRequest;
import com.truckingsystem.pojo.AssignLoadRequest;
import com.truckingsystem.pojo.PickupConfirmationRequest;
import com.truckingsystem.entity.LoadAssignment;
import com.truckingsystem.service.LoadAssignmentService;
import com.truckingsystem.service.LoadStatusService;
import jakarta.validation.Valid;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/loads")
@Tag(name = "Loads", description = "Manage loads, lifecycle status, and driver/truck assignments")
public class LoadController {
    private final LoadStatusService loadStatusService;
    private final LoadAssignmentService loadAssignmentService;

    public LoadController(
            LoadStatusService loadStatusService, LoadAssignmentService loadAssignmentService) {
        this.loadStatusService = loadStatusService;
        this.loadAssignmentService = loadAssignmentService;
    }

    @GetMapping
    @Operation(summary = "List loads")
    public List<Load> list() {
        return loadStatusService.listLoads();
    }

    @GetMapping("/{loadId}")
    @Operation(summary = "Get a load")
    public Load get(@PathVariable UUID loadId) {
        return loadStatusService.getLoad(loadId);
    }

    @PostMapping
    @Operation(summary = "Create a load")
    public ResponseEntity<Load> create(@Valid @RequestBody CreateLoadRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(loadStatusService.createLoad(request));
    }

    @PatchMapping("/{loadId}/status")
    @Operation(summary = "Change load status", description = "Advances a load through its allowed lifecycle or cancels it.")
    public Load changeStatus(
            @PathVariable UUID loadId, @Valid @RequestBody ChangeLoadStatusRequest request) {
        return loadStatusService.changeStatus(loadId, request.status(), request.note());
    }

    @PatchMapping("/{loadId}/pickup")
    @Operation(summary = "Confirm pickup", description = "The driver assigned to the load confirms successful pickup.")
    public Load confirmPickup(
            @PathVariable UUID loadId,
            @Valid @RequestBody(required = false) PickupConfirmationRequest request) {
        return loadStatusService.confirmPickup(loadId, request == null ? null : request.note());
    }

    @PostMapping("/{loadId}/assignment")
    @Operation(summary = "Assign a load", description = "Assigns an accepted load to an active driver and available truck.")
    public ResponseEntity<LoadAssignment> assign(
            @PathVariable UUID loadId, @Valid @RequestBody AssignLoadRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(loadAssignmentService.assignLoad(loadId, request));
    }

}
