package com.truckingsystem.pojo;

import com.truckingsystem.entity.DriverStatus;
import com.truckingsystem.entity.EmploymentType;

import java.util.UUID;

public record CompanyDriverSummary(
        UUID driverId,
        UUID userId,
        String driverCode,
        String firstName,
        String lastName,
        EmploymentType employmentType,
        DriverStatus status) {
}
