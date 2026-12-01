package com.truckingsystem.controller;

import com.truckingsystem.entity.Truck;
import com.truckingsystem.pojo.TruckRequest;
import com.truckingsystem.service.FleetAssetService;
import jakarta.validation.Valid;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/trucks")
@Tag(name = "Trucks", description = "Manage trucks in the selected company")
public class TruckController {
    private final FleetAssetService fleetAssetService;

    public TruckController(FleetAssetService fleetAssetService) {
        this.fleetAssetService = fleetAssetService;
    }

    @GetMapping
    @Operation(summary = "List trucks")
    public List<Truck> list() {
        return fleetAssetService.listTrucks();
    }

    @GetMapping("/{truckId}")
    @Operation(summary = "Get a truck")
    public Truck get(@PathVariable UUID truckId) {
        return fleetAssetService.getTruck(truckId);
    }

    @PostMapping
    @Operation(summary = "Create a truck")
    public ResponseEntity<Truck> create(@Valid @RequestBody TruckRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(fleetAssetService.createTruck(request));
    }

    @PutMapping("/{truckId}")
    @Operation(summary = "Update a truck")
    public Truck update(@PathVariable UUID truckId, @Valid @RequestBody TruckRequest request) {
        return fleetAssetService.updateTruck(truckId, request);
    }
}
