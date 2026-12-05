package com.truckingsystem.pojo;

import com.truckingsystem.entity.DriverStatus;
import com.truckingsystem.entity.EmploymentType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.UUID;

public record DriverRequest(
        @NotBlank @Size(max = 40) String driverCode,
        @NotBlank @Size(max = 80) String firstName,
        @NotBlank @Size(max = 80) String lastName,
        @Size(max = 30) String phone,
        @Size(max = 254) String email,
        @Size(max = 60) String licenseNumber,
        @Size(max = 50) String licenseState,
        @Size(max = 2) String licenseCountry,
        LocalDate licenseExpiryDate,
        LocalDate dateOfBirth,
        EmploymentType employmentType,
        DriverStatus status,
        @Size(max = 160) String emergencyContact,
        @Size(max = 30) String emergencyPhone,
        UUID userId) {
}
