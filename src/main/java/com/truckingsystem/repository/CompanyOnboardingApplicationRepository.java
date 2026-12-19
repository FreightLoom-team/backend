package com.truckingsystem.repository;

import com.truckingsystem.entity.CompanyApplicationStatus;
import com.truckingsystem.entity.CompanyOnboardingApplication;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CompanyOnboardingApplicationRepository
        extends Repository<CompanyOnboardingApplication, UUID> {
    CompanyOnboardingApplication save(CompanyOnboardingApplication application);

    boolean existsByCompanyIdAndApplicantUserIdAndStatus(
            UUID companyId, UUID applicantUserId, CompanyApplicationStatus status);

    List<CompanyOnboardingApplication> findAllByCompanyIdAndStatusOrderByCreatedAtAsc(
            UUID companyId, CompanyApplicationStatus status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select application from CompanyOnboardingApplication application
            where application.id = :applicationId and application.companyId = :companyId
            """)
    Optional<CompanyOnboardingApplication> findByIdAndCompanyIdForUpdate(
            @Param("applicationId") UUID applicationId,
            @Param("companyId") UUID companyId);
}
