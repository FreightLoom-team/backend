package com.truckingsystem.pojo;

import com.truckingsystem.entity.CompanyApplicationType;
import com.truckingsystem.entity.CompanyRole;
import com.truckingsystem.entity.MemberStatus;

import java.util.UUID;

public record CompanyMemberCreateResponse(
        UUID userId,
        UUID membershipId,
        UUID driverId,
        UUID truckId,
        CompanyApplicationType memberType,
        CompanyRole role,
        MemberStatus membershipStatus,
        String email,
        boolean invitationSent) {
}
