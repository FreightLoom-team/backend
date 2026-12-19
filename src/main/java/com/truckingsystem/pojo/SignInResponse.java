package com.truckingsystem.pojo;

import com.truckingsystem.entity.UserStatus;

import java.util.List;
import java.util.UUID;

public record SignInResponse(
        UUID userId,
        String firstName,
        String lastName,
        String email,
        UserStatus accountStatus,
        String accessToken,
        String refreshToken,
        Long expiresIn,
        String tokenType,
        List<CompanyMembershipSummary> memberships) {
}
