package com.truckingsystem.pojo;

import java.util.UUID;

public record CompanyDispatcherSummary(
        UUID userId,
        String firstName,
        String lastName,
        String email) {
}
