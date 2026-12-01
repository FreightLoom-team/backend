package com.truckingsystem.pojo;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record AssignLoadRequest(
        @NotNull UUID driverId,
        @NotNull UUID truckId,
        @Size(max = 4000) String notes) {
}
