package com.truckingsystem.controller;

import com.truckingsystem.entity.Driver;
import com.truckingsystem.pojo.DriverRequest;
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
@RequestMapping("/api/v1/drivers")
@Tag(name = "Drivers", description = "Manage drivers in the selected company")
public class DriverController {
    private final FleetAssetService fleetAssetService;

    public DriverController(FleetAssetService fleetAssetService) {
        this.fleetAssetService = fleetAssetService;
    }

    @GetMapping
    @Operation(summary = "List drivers")
    public List<Driver> list() {
        return fleetAssetService.listDrivers();
    }

    @GetMapping("/{driverId}")
    @Operation(summary = "Get a driver")
    public Driver get(@PathVariable UUID driverId) {
        return fleetAssetService.getDriver(driverId);
    }

    @PostMapping
    @Operation(summary = "Create a driver", description = "Creates a driver record. Optionally link an active DRIVER membership using userId.")
    public ResponseEntity<Driver> create(@Valid @RequestBody DriverRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(fleetAssetService.createDriver(request));
    }

    @PutMapping("/{driverId}")
    @Operation(summary = "Update a driver")
    public Driver update(@PathVariable UUID driverId, @Valid @RequestBody DriverRequest request) {
        return fleetAssetService.updateDriver(driverId, request);
    }
}
