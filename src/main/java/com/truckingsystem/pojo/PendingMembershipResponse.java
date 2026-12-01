package com.truckingsystem.pojo;

import com.truckingsystem.entity.CompanyRole;

import java.time.Instant;
import java.util.UUID;

public record PendingMembershipResponse(
        UUID membershipId,
        UUID companyId,
        UUID userId,
        String firstName,
        String lastName,
        String email,
        CompanyRole requestedRole,
        Instant requestedAt) {
}
