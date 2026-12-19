package com.truckingsystem.pojo;

import java.util.List;
import java.util.UUID;

public record CompanyInformationResponse(
        UUID companyId,
        String legalName,
        String displayName,
        String email,
        String phone,
        String website,
        String addressLine1,
        String addressLine2,
        String city,
        String stateProvince,
        String postalCode,
        String countryCode,
        List<CompanyDriverSummary> drivers,
        List<CompanyDispatcherSummary> dispatchers,
        List<CompanyTruckSummary> trucks) {
}
