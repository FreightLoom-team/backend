package com.truckingsystem.pojo;

import com.truckingsystem.entity.CompanyRole;
import com.truckingsystem.entity.MemberStatus;

import java.util.UUID;

public record CompanyOnboardingResponse(
        UUID membershipId,
        UUID companyId,
        String companyName,
        CompanyRole role,
        MemberStatus membershipStatus) {
}
