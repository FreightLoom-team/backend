package com.truckingsystem.pojo;

import com.truckingsystem.entity.CompanyApplicationStatus;
import com.truckingsystem.entity.CompanyApplicationType;

import java.time.Instant;
import java.util.UUID;

public record CompanyApplicationResponse(
        UUID applicationId,
        UUID companyId,
        UUID applicantUserId,
        String applicantFirstName,
        String applicantLastName,
        String applicantEmail,
        CompanyApplicationType applicationType,
        CompanyApplicationStatus status,
        DriverRequest driver,
        TruckRequest truck,
        String dispatcherPhone,
        Instant submittedAt) {
}
