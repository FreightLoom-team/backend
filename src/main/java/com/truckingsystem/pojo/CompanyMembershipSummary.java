package com.truckingsystem.pojo;

import com.truckingsystem.entity.CompanyRole;

import java.util.UUID;

public record CompanyMembershipSummary(
        UUID companyId,
        String companyName,
        CompanyRole role) {
}
