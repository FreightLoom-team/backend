package com.truckingsystem.service;

import com.truckingsystem.common.InvalidMembershipStateException;
import com.truckingsystem.common.ResourceNotFoundException;
import com.truckingsystem.common.TenantContext;
import com.truckingsystem.entity.CompanyApplicationStatus;
import com.truckingsystem.entity.CompanyApplicationType;
import com.truckingsystem.entity.CompanyMembership;
import com.truckingsystem.entity.CompanyOnboardingApplication;
import com.truckingsystem.entity.CompanyRole;
import com.truckingsystem.entity.CompanyStatus;
import com.truckingsystem.entity.Driver;
import com.truckingsystem.entity.DriverStatus;
import com.truckingsystem.entity.EmploymentType;
import com.truckingsystem.entity.InAppNotification;
import com.truckingsystem.entity.MemberStatus;
import com.truckingsystem.entity.Truck;
import com.truckingsystem.entity.TruckStatus;
import com.truckingsystem.entity.UserAccount;
import com.truckingsystem.entity.UserStatus;
import com.truckingsystem.pojo.CompanyApplicationRequest;
import com.truckingsystem.pojo.CompanyApplicationResponse;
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
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class CompanyApplicationService {
    private final CompanyOnboardingApplicationRepository applicationRepository;
    private final CompanyRepository companyRepository;
    private final CompanyMembershipRepository membershipRepository;
    private final UserAccountRepository userAccountRepository;
    private final DriverRepository driverRepository;
    private final TruckRepository truckRepository;
    private final InAppNotificationRepository notificationRepository;
    private final TenantDatabaseContext tenantDatabaseContext;

    public CompanyApplicationService(
            CompanyOnboardingApplicationRepository applicationRepository,
            CompanyRepository companyRepository,
            CompanyMembershipRepository membershipRepository,
            UserAccountRepository userAccountRepository,
            DriverRepository driverRepository,
            TruckRepository truckRepository,
            InAppNotificationRepository notificationRepository,
            TenantDatabaseContext tenantDatabaseContext) {
        this.applicationRepository = applicationRepository;
        this.companyRepository = companyRepository;
        this.membershipRepository = membershipRepository;
        this.userAccountRepository = userAccountRepository;
        this.driverRepository = driverRepository;
        this.truckRepository = truckRepository;
        this.notificationRepository = notificationRepository;
        this.tenantDatabaseContext = tenantDatabaseContext;
    }

    @Transactional
    public CompanyApplicationResponse submit(String externalSubject, CompanyApplicationRequest request) {
        UserAccount applicant = userAccountRepository
                .findByExternalSubjectAndStatus(externalSubject, UserStatus.ACTIVE)
                .orElseThrow(() -> new AccessDeniedException("An active account is required to apply"));
        var company = companyRepository.findByIdAndStatus(request.companyId(), CompanyStatus.ACTIVE)
                .orElseThrow(() -> new ResourceNotFoundException("Company not found"));
        tenantDatabaseContext.activate(company.getId());

        validateApplication(request, applicant);
        if (membershipRepository.findByCompanyIdAndUserId(company.getId(), applicant.getId()).isPresent()
                || applicationRepository.existsByCompanyIdAndApplicantUserIdAndStatus(
                        company.getId(), applicant.getId(), CompanyApplicationStatus.PENDING)) {
            throw new InvalidMembershipStateException(
                    "A membership or pending application already exists for this company");
        }

        CompanyOnboardingApplication application = new CompanyOnboardingApplication();
        application.setCompanyId(company.getId());
        application.setApplicantUserId(applicant.getId());
        application.setApplicationType(request.applicationType());
        if (request.applicationType() == CompanyApplicationType.DISPATCHER) {
            application.setDispatcherPhone(request.dispatcherPhone());
        } else {
            copyDriver(request.driver(), application);
        }
        if (request.applicationType() == CompanyApplicationType.CONTRACTOR) {
            copyTruck(request.truck(), application);
        }
        application = applicationRepository.save(application);

        List<CompanyMembership> companyAdmins = membershipRepository.findAllByCompanyIdAndRoleAndStatus(
                company.getId(), CompanyRole.COMPANY_ADMIN, MemberStatus.ACTIVE);
        if (companyAdmins.isEmpty()) {
            throw new InvalidMembershipStateException(
                    "This company does not currently have an active administrator to notify");
        }
        for (CompanyMembership admin : companyAdmins) {
            InAppNotification notification = new InAppNotification();
            notification.setCompanyId(company.getId());
            notification.setRecipientUserId(admin.getUserId());
            notification.setNotificationType("COMPANY_ONBOARDING_APPLICATION");
            notification.setTitle("New company join application");
            notification.setMessage(applicant.getFirstName() + " " + applicant.getLastName()
                    + " submitted a " + request.applicationType().name().toLowerCase()
                    + " application.");
            notification.setRelatedApplicationId(application.getId());
            notificationRepository.save(notification);
        }

        return toResponse(application, applicant);
    }

    @Transactional(readOnly = true)
    public List<CompanyApplicationResponse> listPending() {
        TenantContext.Scope scope = requireAdminScope();
        tenantDatabaseContext.activate(scope.companyId());
        List<CompanyOnboardingApplication> applications =
                applicationRepository.findAllByCompanyIdAndStatusOrderByCreatedAtAsc(
                        scope.companyId(), CompanyApplicationStatus.PENDING);
        Map<UUID, UserAccount> usersById = userAccountRepository.findAllById(
                        applications.stream().map(CompanyOnboardingApplication::getApplicantUserId).toList())
                .stream()
                .collect(Collectors.toMap(UserAccount::getId, Function.identity()));
        return applications.stream()
                .map(application -> {
                    UserAccount applicant = usersById.get(application.getApplicantUserId());
                    if (applicant == null) {
                        throw new IllegalStateException("Application references a missing user");
                    }
                    return toResponse(application, applicant);
                })
                .toList();
    }

    @Transactional
    public CompanyApplicationResponse approve(UUID applicationId) {
        TenantContext.Scope scope = requireAdminScope();
        tenantDatabaseContext.activate(scope.companyId());
        CompanyOnboardingApplication application = pendingApplication(applicationId, scope.companyId());
        UserAccount applicant = userAccountRepository.findById(application.getApplicantUserId())
                .filter(user -> user.getStatus() == UserStatus.ACTIVE)
                .orElseThrow(() -> new InvalidMembershipStateException(
                        "The applicant account is no longer active"));
        if (membershipRepository.findByCompanyIdAndUserId(scope.companyId(), applicant.getId()).isPresent()) {
            throw new InvalidMembershipStateException("The applicant already has a membership in this company");
        }

        CompanyRole role = application.getApplicationType() == CompanyApplicationType.DISPATCHER
                ? CompanyRole.DISPATCHER
                : CompanyRole.DRIVER;
        CompanyMembership membership = new CompanyMembership();
        membership.setCompanyId(scope.companyId());
        membership.setUserId(applicant.getId());
        membership.setRole(role);
        membership.setStatus(MemberStatus.ACTIVE);
        membership.setJoinedAt(Instant.now());
        membership.setCreatedAt(Instant.now());
        membershipRepository.save(membership);

        if (role == CompanyRole.DRIVER) {
            Driver driver = createDriver(application, scope.companyId(), applicant.getId());
            if (application.getApplicationType() == CompanyApplicationType.CONTRACTOR) {
                createContractorTruck(application, scope.companyId(), driver.getId());
            }
        }

        application.setStatus(CompanyApplicationStatus.APPROVED);
        application.setReviewedByUserId(scope.userId());
        application.setReviewedAt(Instant.now());
        applicationRepository.save(application);
        return toResponse(application, applicant);
    }

    @Transactional
    public CompanyApplicationResponse reject(UUID applicationId) {
        TenantContext.Scope scope = requireAdminScope();
        tenantDatabaseContext.activate(scope.companyId());
        CompanyOnboardingApplication application = pendingApplication(applicationId, scope.companyId());
        UserAccount applicant = userAccountRepository.findById(application.getApplicantUserId())
                .orElseThrow(() -> new IllegalStateException("Application references a missing user"));
        application.setStatus(CompanyApplicationStatus.REJECTED);
        application.setReviewedByUserId(scope.userId());
        application.setReviewedAt(Instant.now());
        applicationRepository.save(application);
        return toResponse(application, applicant);
    }

    private void validateApplication(CompanyApplicationRequest request, UserAccount applicant) {
        switch (request.applicationType()) {
            case DRIVER -> {
                if (request.driver() == null || request.truck() != null) {
                    throw new InvalidMembershipStateException(
                            "A DRIVER application requires driver details and must not include truck details");
                }
            }
            case DISPATCHER -> {
                if (request.driver() != null || request.truck() != null) {
                    throw new InvalidMembershipStateException(
                            "A DISPATCHER application must not include driver or truck details");
                }
            }
            case CONTRACTOR -> {
                if (request.driver() == null || request.truck() == null) {
                    throw new InvalidMembershipStateException(
                            "A CONTRACTOR application requires both driver and truck details");
                }
            }
        }
        if (request.driver() != null && request.driver().userId() != null
                && !request.driver().userId().equals(applicant.getId())) {
            throw new InvalidMembershipStateException("Driver userId must match the signed-in account");
        }
    }

    private CompanyOnboardingApplication pendingApplication(UUID id, UUID companyId) {
        CompanyOnboardingApplication application = applicationRepository
                .findByIdAndCompanyIdForUpdate(id, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Company application not found"));
        if (application.getStatus() != CompanyApplicationStatus.PENDING) {
            throw new InvalidMembershipStateException("Only pending applications can be reviewed");
        }
        return application;
    }

    private Driver createDriver(CompanyOnboardingApplication application, UUID companyId, UUID userId) {
        if (driverRepository.existsByCompanyIdAndDriverCode(companyId, application.getDriverCode())) {
            throw new InvalidMembershipStateException("The requested driver code is already in use");
        }
        Driver driver = new Driver();
        driver.setCompanyId(companyId);
        driver.setUserId(userId);
        driver.setDriverCode(application.getDriverCode());
        driver.setFirstName(application.getDriverFirstName());
        driver.setLastName(application.getDriverLastName());
        driver.setPhone(application.getDriverPhone());
        driver.setEmail(application.getDriverEmail());
        driver.setLicenseNumber(application.getLicenseNumber());
        driver.setLicenseState(application.getLicenseState());
        driver.setLicenseCountry(application.getLicenseCountry());
        driver.setLicenseExpiryDate(application.getLicenseExpiryDate());
        driver.setDateOfBirth(application.getDateOfBirth());
        driver.setEmploymentType(application.getApplicationType() == CompanyApplicationType.CONTRACTOR
                ? EmploymentType.CONTRACTOR
                : EmploymentType.COMPANY);
        driver.setStatus(DriverStatus.ACTIVE);
        driver.setEmergencyContact(application.getEmergencyContact());
        driver.setEmergencyPhone(application.getEmergencyPhone());
        return driverRepository.save(driver);
    }

    private void createContractorTruck(
            CompanyOnboardingApplication application, UUID companyId, UUID driverId) {
        if (truckRepository.existsByCompanyIdAndTruckNumber(companyId, application.getTruckNumber())) {
            throw new InvalidMembershipStateException("The requested truck number is already in use");
        }
        Truck truck = new Truck();
        truck.setCompanyId(companyId);
        truck.setOwnerDriverId(driverId);
        truck.setTruckNumber(application.getTruckNumber());
        truck.setVin(application.getTruckVin());
        truck.setMake(application.getTruckMake());
        truck.setModel(application.getTruckModel());
        truck.setModelYear(application.getTruckModelYear());
        truck.setLicensePlate(application.getTruckLicensePlate());
        truck.setPlateState(application.getTruckPlateState());
        truck.setTruckType(application.getTruckType());
        truck.setCapacityLbs(application.getTruckCapacityLbs());
        truck.setStatus(TruckStatus.AVAILABLE);
        truckRepository.save(truck);
    }

    private void copyDriver(DriverRequest request, CompanyOnboardingApplication application) {
        application.setDriverCode(request.driverCode().trim());
        application.setDriverFirstName(request.firstName().trim());
        application.setDriverLastName(request.lastName().trim());
        application.setDriverPhone(request.phone());
        application.setDriverEmail(request.email());
        application.setLicenseNumber(request.licenseNumber());
        application.setLicenseState(request.licenseState());
        application.setLicenseCountry(request.licenseCountry() == null ? "US" : request.licenseCountry());
        application.setLicenseExpiryDate(request.licenseExpiryDate());
        application.setDateOfBirth(request.dateOfBirth());
        application.setEmergencyContact(request.emergencyContact());
        application.setEmergencyPhone(request.emergencyPhone());
    }

    private void copyTruck(TruckRequest request, CompanyOnboardingApplication application) {
        application.setTruckNumber(request.truckNumber().trim());
        application.setTruckVin(request.vin());
        application.setTruckMake(request.make());
        application.setTruckModel(request.model());
        application.setTruckModelYear(request.modelYear());
        application.setTruckLicensePlate(request.licensePlate());
        application.setTruckPlateState(request.plateState());
        application.setTruckType(request.truckType());
        application.setTruckCapacityLbs(request.capacityLbs());
    }

    private CompanyApplicationResponse toResponse(
            CompanyOnboardingApplication application, UserAccount applicant) {
        DriverRequest driver = application.getDriverCode() == null ? null : new DriverRequest(
                application.getDriverCode(), application.getDriverFirstName(), application.getDriverLastName(),
                application.getDriverPhone(), application.getDriverEmail(), application.getLicenseNumber(),
                application.getLicenseState(), application.getLicenseCountry(), application.getLicenseExpiryDate(),
                application.getDateOfBirth(), application.getApplicationType() == CompanyApplicationType.CONTRACTOR
                        ? EmploymentType.CONTRACTOR : EmploymentType.COMPANY,
                DriverStatus.ACTIVE, application.getEmergencyContact(), application.getEmergencyPhone(),
                applicant.getId());
        TruckRequest truck = application.getTruckNumber() == null ? null : new TruckRequest(
                application.getTruckNumber(), application.getTruckVin(), application.getTruckMake(),
                application.getTruckModel(), application.getTruckModelYear(), application.getTruckLicensePlate(),
                application.getTruckPlateState(), application.getTruckType(), application.getTruckCapacityLbs(),
                TruckStatus.AVAILABLE);
        return new CompanyApplicationResponse(
                application.getId(), application.getCompanyId(), applicant.getId(),
                applicant.getFirstName(), applicant.getLastName(), applicant.getEmail(),
                application.getApplicationType(), application.getStatus(), driver, truck,
                application.getDispatcherPhone(), application.getCreatedAt());
    }

    private TenantContext.Scope requireAdminScope() {
        TenantContext.Scope scope = TenantContext.current()
                .orElseThrow(() -> new IllegalStateException("Tenant scope is not established"));
        tenantDatabaseContext.activate(scope.companyId());
        boolean companyAdmin = membershipRepository.existsByCompanyIdAndUserIdAndRoleInAndStatus(
                scope.companyId(), scope.userId(), List.of(CompanyRole.COMPANY_ADMIN), MemberStatus.ACTIVE);
        if (!companyAdmin) {
            throw new AccessDeniedException("Only the company owner can review applications");
        }
        return scope;
    }
}
