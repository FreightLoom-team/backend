package com.truckingsystem.controller;

import com.truckingsystem.entity.Trailer;
import com.truckingsystem.pojo.TrailerRequest;
import com.truckingsystem.service.FleetAssetService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/trailers")
@Tag(name = "Trailers", description = "Manage trailers in the selected company")
public class TrailerController {
    private final FleetAssetService fleetAssetService;

    public TrailerController(FleetAssetService fleetAssetService) {
        this.fleetAssetService = fleetAssetService;
    }

    @PostMapping
    @Operation(summary = "Create a trailer", description = "Company administrators and fleet managers can add a trailer.")
    public ResponseEntity<Trailer> create(@Valid @RequestBody TrailerRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(fleetAssetService.createTrailer(request));
    }
}
