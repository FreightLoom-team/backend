package com.truckingsystem.pojo;

import java.util.UUID;

public record CompanySearchResponse(
        UUID companyId,
        String legalName,
        String displayName,
        String city,
        String stateProvince,
        String countryCode) {
}
