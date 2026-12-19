package com.truckingsystem.pojo;

import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record AcceptCompanyInvitationRequest(@NotNull UUID companyId) {
}
