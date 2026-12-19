package com.truckingsystem.pojo;

import com.truckingsystem.entity.CompanyApplicationType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record CompanyApplicationRequest(
        @NotNull UUID companyId,
        @NotNull CompanyApplicationType applicationType,
        @Valid DriverRequest driver,
        @Valid TruckRequest truck,
        @Size(max = 30) String dispatcherPhone) {
}
