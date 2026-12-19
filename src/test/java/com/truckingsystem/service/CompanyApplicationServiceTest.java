package com.truckingsystem.service;

import com.truckingsystem.common.TenantContext;
import com.truckingsystem.entity.CompanyApplicationStatus;
import com.truckingsystem.entity.CompanyApplicationType;
import com.truckingsystem.entity.CompanyMembership;
import com.truckingsystem.entity.CompanyOnboardingApplication;
import com.truckingsystem.entity.CompanyRole;
import com.truckingsystem.entity.CompanyStatus;
import com.truckingsystem.entity.Driver;
import com.truckingsystem.entity.EmploymentType;
import com.truckingsystem.entity.InAppNotification;
import com.truckingsystem.entity.MemberStatus;
import com.truckingsystem.entity.Truck;
import com.truckingsystem.entity.UserAccount;
import com.truckingsystem.entity.UserStatus;
import com.truckingsystem.pojo.CompanyApplicationRequest;
import com.truckingsystem.pojo.DriverRequest;
import com.truckingsystem.pojo.TruckRequest;
import com.truckingsystem.repository.CompanyMembershipRepository;
import com.truckingsystem.repository.CompanyOnboardingApplicationRepository;
import com.truckingsystem.repository.CompanyRepository;
import com.truckingsystem.repository.DriverRepository;
import com.truckingsystem.repository.InAppNotificationRepository;
import com.truckingsystem.repository.TruckRepository;
import com.truckingsystem.repository.UserAccountRepository;
import com.truckingsystem.security.TenantDatabaseContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CompanyApplicationServiceTest {
    private final CompanyOnboardingApplicationRepository applications =
            mock(CompanyOnboardingApplicationRepository.class);
    private final CompanyRepository companies = mock(CompanyRepository.class);
    private final CompanyMembershipRepository memberships = mock(CompanyMembershipRepository.class);
    private final UserAccountRepository users = mock(UserAccountRepository.class);
    private final DriverRepository drivers = mock(DriverRepository.class);
    private final TruckRepository trucks = mock(TruckRepository.class);
    private final InAppNotificationRepository notifications = mock(InAppNotificationRepository.class);
    private final TenantDatabaseContext tenantDatabaseContext = mock(TenantDatabaseContext.class);
    private final CompanyApplicationService service = new CompanyApplicationService(
            applications, companies, memberships, users, drivers, trucks, notifications, tenantDatabaseContext);

    @AfterEach
    void clearTenantScope() {
        TenantContext.clear();
    }

    @Test
    void contractorApplicationNotifiesCompanyAdminsAndStoresBothProfilesPendingApproval() {
        UUID userId = UUID.randomUUID();
        UUID companyId = UUID.randomUUID();
        UUID applicationId = UUID.randomUUID();
        UserAccount applicant = activeUser(userId);
        var company = new com.truckingsystem.entity.Company();
        company.setId(companyId);
        company.setDisplayName("Haul Co.");
        CompanyMembership admin = new CompanyMembership();
        admin.setUserId(UUID.randomUUID());
        when(users.findByExternalSubjectAndStatus("subject", UserStatus.ACTIVE))
                .thenReturn(Optional.of(applicant));
        when(companies.findByIdAndStatus(companyId, CompanyStatus.ACTIVE)).thenReturn(Optional.of(company));
        when(memberships.findByCompanyIdAndUserId(companyId, userId)).thenReturn(Optional.empty());
        when(applications.existsByCompanyIdAndApplicantUserIdAndStatus(
                companyId, userId, CompanyApplicationStatus.PENDING)).thenReturn(false);
        when(memberships.findAllByCompanyIdAndRoleAndStatus(
                companyId, CompanyRole.COMPANY_ADMIN, MemberStatus.ACTIVE)).thenReturn(List.of(admin));
        when(applications.save(any(CompanyOnboardingApplication.class))).thenAnswer(invocation -> {
            CompanyOnboardingApplication application = invocation.getArgument(0);
            application.setId(applicationId);
            return application;
        });

        var request = new CompanyApplicationRequest(
                companyId,
                CompanyApplicationType.CONTRACTOR,
                driverRequest(null),
                truckRequest(),
                null);
        var response = service.submit("subject", request);

        assertEquals(applicationId, response.applicationId());
        assertEquals(CompanyApplicationStatus.PENDING, response.status());
        assertEquals(CompanyApplicationType.CONTRACTOR, response.applicationType());
        assertEquals("OWNER-TRUCK-1", response.truck().truckNumber());
        var notificationCaptor = org.mockito.ArgumentCaptor.forClass(InAppNotification.class);
        verify(notifications).save(notificationCaptor.capture());
        assertEquals(admin.getUserId(), notificationCaptor.getValue().getRecipientUserId());
        assertEquals(applicationId, notificationCaptor.getValue().getRelatedApplicationId());
    }

    @Test
    void approvalCreatesContractorMembershipDriverAndOwnedTruck() {
        UUID userId = UUID.randomUUID();
        UUID companyId = UUID.randomUUID();
        UUID ownerId = UUID.randomUUID();
        UUID applicationId = UUID.randomUUID();
        TenantContext.set(companyId, ownerId);
        UserAccount applicant = activeUser(userId);
        CompanyOnboardingApplication application = pendingContractor(applicationId, companyId, userId);

        when(memberships.existsByCompanyIdAndUserIdAndRoleInAndStatus(
                eq(companyId), eq(ownerId), anyCollection(), eq(MemberStatus.ACTIVE))).thenReturn(true);
        when(applications.findByIdAndCompanyIdForUpdate(applicationId, companyId))
                .thenReturn(Optional.of(application));
        when(users.findById(userId)).thenReturn(Optional.of(applicant));
        when(memberships.findByCompanyIdAndUserId(companyId, userId)).thenReturn(Optional.empty());
        when(drivers.existsByCompanyIdAndDriverCode(companyId, "DRV-101")).thenReturn(false);
        when(trucks.existsByCompanyIdAndTruckNumber(companyId, "OWNER-TRUCK-1")).thenReturn(false);
        when(drivers.save(any(Driver.class))).thenAnswer(invocation -> {
            Driver driver = invocation.getArgument(0);
            driver.setId(UUID.randomUUID());
            return driver;
        });

        var response = service.approve(applicationId);

        assertEquals(CompanyApplicationStatus.APPROVED, response.status());
        var membershipCaptor = org.mockito.ArgumentCaptor.forClass(CompanyMembership.class);
        verify(memberships).save(membershipCaptor.capture());
        assertEquals(CompanyRole.DRIVER, membershipCaptor.getValue().getRole());
        assertEquals(MemberStatus.ACTIVE, membershipCaptor.getValue().getStatus());
        var driverCaptor = org.mockito.ArgumentCaptor.forClass(Driver.class);
        verify(drivers).save(driverCaptor.capture());
        assertEquals(EmploymentType.CONTRACTOR, driverCaptor.getValue().getEmploymentType());
        assertEquals(userId, driverCaptor.getValue().getUserId());
        var truckCaptor = org.mockito.ArgumentCaptor.forClass(Truck.class);
        verify(trucks).save(truckCaptor.capture());
        assertEquals(driverCaptor.getValue().getId(), truckCaptor.getValue().getOwnerDriverId());
        assertEquals(companyId, truckCaptor.getValue().getCompanyId());
    }

    private UserAccount activeUser(UUID id) {
        UserAccount user = new UserAccount();
        user.setId(id);
        user.setExternalSubject("subject");
        user.setStatus(UserStatus.ACTIVE);
        user.setFirstName("Casey");
        user.setLastName("Driver");
        user.setEmail("casey@example.com");
        return user;
    }

    private CompanyOnboardingApplication pendingContractor(
            UUID applicationId, UUID companyId, UUID userId) {
        CompanyOnboardingApplication application = new CompanyOnboardingApplication();
        application.setId(applicationId);
        application.setCompanyId(companyId);
        application.setApplicantUserId(userId);
        application.setApplicationType(CompanyApplicationType.CONTRACTOR);
        application.setStatus(CompanyApplicationStatus.PENDING);
        application.setDriverCode("DRV-101");
        application.setDriverFirstName("Casey");
        application.setDriverLastName("Driver");
        application.setDriverEmail("casey@example.com");
        application.setTruckNumber("OWNER-TRUCK-1");
        application.setTruckCapacityLbs(new BigDecimal("45000"));
        return application;
    }

    private DriverRequest driverRequest(UUID userId) {
        return new DriverRequest(
                "DRV-101", "Casey", "Driver", "+15551234567", "casey@example.com",
                "D1234567", "CA", "US", null, null, EmploymentType.COMPANY,
                null, null, null, userId);
    }

    private TruckRequest truckRequest() {
        return new TruckRequest(
                "OWNER-TRUCK-1", null, "Freightliner", "Cascadia", (short) 2022,
                "ABC1234", "CA", "TRACTOR", new BigDecimal("45000"), null);
    }
}
