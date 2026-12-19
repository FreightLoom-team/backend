package com.truckingsystem.pojo;

import com.truckingsystem.entity.TruckStatus;

import java.util.UUID;

public record CompanyTruckSummary(
        UUID truckId,
        String truckNumber,
        String make,
        String model,
        Short modelYear,
        String truckType,
        TruckStatus status,
        UUID ownerDriverId) {
}
