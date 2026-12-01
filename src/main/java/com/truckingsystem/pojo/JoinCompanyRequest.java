package com.truckingsystem.pojo;

import com.truckingsystem.entity.CompanyRole;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record JoinCompanyRequest(
        @NotNull UUID companyId,
        @NotNull CompanyRole requestedRole) {
}
