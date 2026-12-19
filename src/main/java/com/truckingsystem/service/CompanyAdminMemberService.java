package com.truckingsystem.service;

import com.truckingsystem.common.InvalidMembershipStateException;
import com.truckingsystem.common.TenantContext;
import com.truckingsystem.entity.CompanyApplicationType;
import com.truckingsystem.entity.CompanyMembership;
import com.truckingsystem.entity.CompanyRole;
import com.truckingsystem.entity.Driver;
import com.truckingsystem.entity.DriverStatus;
import com.truckingsystem.entity.EmploymentType;
import com.truckingsystem.entity.MemberStatus;
import com.truckingsystem.entity.Truck;
import com.truckingsystem.entity.TruckStatus;
import com.truckingsystem.entity.UserAccount;
import com.truckingsystem.entity.UserStatus;
import com.truckingsystem.pojo.CompanyMemberCreateRequest;
import com.truckingsystem.pojo.CompanyMemberCreateResponse;
import com.truckingsystem.repository.CompanyMembershipRepository;
import com.truckingsystem.repository.DriverRepository;
import com.truckingsystem.repository.TruckRepository;
import com.truckingsystem.repository.UserAccountRepository;
import com.truckingsystem.security.TenantDatabaseContext;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
public class CompanyAdminMemberService {
    private final CompanyMembershipRepository membershipRepository;
    private final UserAccountRepository userAccountRepository;
    private final DriverRepository driverRepository;
    private final TruckRepository truckRepository;
    private final SupabaseAuthClient supabaseAuthClient;
    private final TenantDatabaseContext tenantDatabaseContext;

    public CompanyAdminMemberService(
            CompanyMembershipRepository membershipRepository,
            UserAccountRepository userAccountRepository,
            DriverRepository driverRepository,
            TruckRepository truckRepository,
            SupabaseAuthClient supabaseAuthClient,
            TenantDatabaseContext tenantDatabaseContext) {
        this.membershipRepository = membershipRepository;
        this.userAccountRepository = userAccountRepository;
        this.driverRepository = driverRepository;
        this.truckRepository = truckRepository;
        this.supabaseAuthClient = supabaseAuthClient;
        this.tenantDatabaseContext = tenantDatabaseContext;
    }

    @Transactional
    public CompanyMemberCreateResponse create(CompanyMemberCreateRequest request) {
        TenantContext.Scope scope = requireCompanyAdmin();
        tenantDatabaseContext.activate(scope.companyId());
        validateRequest(request);
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        if (request.driver() != null
                && request.driver().email() != null
                && !email.equalsIgnoreCase(request.driver().email().trim())) {
            throw new InvalidMembershipStateException(
                    "The driver profile email must match the email being added");
        }

        UserAccount user = userAccountRepository.findByEmailIgnoreCase(email).orElse(null);
        if (request.memberType() != CompanyApplicationType.DISPATCHER) {
            if (driverRepository.existsByCompanyIdAndDriverCode(
                    scope.companyId(), request.driver().driverCode().trim())) {
                throw new InvalidMembershipStateException("The driver code is already in use");
            }
            if (request.memberType() == CompanyApplicationType.CONTRACTOR
                    && truckRepository.existsByCompanyIdAndTruckNumber(
                            scope.companyId(), request.truck().truckNumber().trim())) {
                throw new InvalidMembershipStateException("The truck number is already in use");
            }
        }
        if (request.driver() != null) {
            if (request.driver().userId() != null) {
                throw new InvalidMembershipStateException(
                        "Do not supply driver userId; the account is selected by email");
            }
            if (!request.driver().firstName().equalsIgnoreCase(request.firstName().trim())
                    || !request.driver().lastName().equalsIgnoreCase(request.lastName().trim())) {
                throw new InvalidMembershipStateException(
                        "Driver profile name must match the member name");
            }
        }
        if (user != null
                && membershipRepository.findByCompanyIdAndUserId(scope.companyId(), user.getId()).isPresent()) {
            throw new InvalidMembershipStateException("This user already has a membership in the company");
        }
        if (user != null
                && (!user.getFirstName().equalsIgnoreCase(request.firstName().trim())
                    || !user.getLastName().equalsIgnoreCase(request.lastName().trim()))) {
            throw new InvalidMembershipStateException(
                    "The name must match the existing user's account profile");
        }
        boolean invitationSent = false;
        MemberStatus membershipStatus = MemberStatus.ACTIVE;
        if (user == null) {
            SupabaseAuthClient.SupabaseUser invitedIdentity = supabaseAuthClient.inviteUserByEmail(
                    email, request.firstName().trim(), request.lastName().trim(),
                    scope.companyId(), toRole(request.memberType()).name());
            user = new UserAccount();
            user.setExternalSubject(invitedIdentity.subject());
            user.setEmail(email);
            user.setFirstName(request.firstName().trim());
            user.setLastName(request.lastName().trim());
            user.setDisplayName(user.getFirstName() + " " + user.getLastName());
            user.setStatus(UserStatus.INVITED);
            user = userAccountRepository.saveAndFlush(user);
            membershipStatus = MemberStatus.INVITED;
            invitationSent = true;
        } else if (user.getStatus() != UserStatus.ACTIVE) {
            throw new InvalidMembershipStateException(
                    "This email already has an account that is not active; ask the user to finish account confirmation");
        }

        CompanyMembership membership = new CompanyMembership();
        membership.setCompanyId(scope.companyId());
        membership.setUserId(user.getId());
        membership.setRole(toRole(request.memberType()));
        membership.setStatus(membershipStatus);
        membership.setInvitedByUserId(scope.userId());
        membership.setJoinedAt(membershipStatus == MemberStatus.ACTIVE ? Instant.now() : null);
        membership.setCreatedAt(Instant.now());
        membership = membershipRepository.save(membership);

        UUID driverId = null;
        UUID truckId = null;
        if (request.memberType() != CompanyApplicationType.DISPATCHER) {
            Driver driver = createDriver(scope.companyId(), user, request, membershipStatus);
            driverId = driver.getId();
            if (request.memberType() == CompanyApplicationType.CONTRACTOR) {
                Truck truck = createTruck(scope.companyId(), driver.getId(), request, membershipStatus);
                truckId = truck.getId();
            }
        }

        return new CompanyMemberCreateResponse(
                user.getId(), membership.getId(), driverId, truckId, request.memberType(),
                membership.getRole(), membership.getStatus(), user.getEmail(), invitationSent);
    }

    private void validateRequest(CompanyMemberCreateRequest request) {
        switch (request.memberType()) {
            case DRIVER -> {
                if (request.driver() == null || request.truck() != null) {
                    throw new InvalidMembershipStateException(
                            "A DRIVER requires driver details and must not include truck details");
                }
            }
            case DISPATCHER -> {
                if (request.driver() != null || request.truck() != null) {
                    throw new InvalidMembershipStateException(
                            "A DISPATCHER must not include driver or truck details");
                }
            }
            case CONTRACTOR -> {
                if (request.driver() == null || request.truck() == null) {
                    throw new InvalidMembershipStateException(
                            "A CONTRACTOR requires both driver and truck details");
                }
            }
        }
    }

    private Driver createDriver(
            UUID companyId, UserAccount user, CompanyMemberCreateRequest request, MemberStatus membershipStatus) {
        var profile = request.driver();
        Driver driver = new Driver();
        driver.setCompanyId(companyId);
        driver.setUserId(user.getId());
        driver.setDriverCode(profile.driverCode().trim());
        driver.setFirstName(user.getFirstName());
        driver.setLastName(user.getLastName());
        driver.setPhone(profile.phone());
        driver.setEmail(user.getEmail());
        driver.setLicenseNumber(profile.licenseNumber());
        driver.setLicenseState(profile.licenseState());
        driver.setLicenseCountry(profile.licenseCountry() == null ? "US" : profile.licenseCountry());
        driver.setLicenseExpiryDate(profile.licenseExpiryDate());
        driver.setDateOfBirth(profile.dateOfBirth());
        driver.setEmploymentType(request.memberType() == CompanyApplicationType.CONTRACTOR
                ? EmploymentType.CONTRACTOR : EmploymentType.COMPANY);
        driver.setStatus(membershipStatus == MemberStatus.ACTIVE
                ? DriverStatus.ACTIVE : DriverStatus.INACTIVE);
        driver.setEmergencyContact(profile.emergencyContact());
        driver.setEmergencyPhone(profile.emergencyPhone());
        return driverRepository.save(driver);
    }

    private Truck createTruck(
            UUID companyId, UUID driverId, CompanyMemberCreateRequest request, MemberStatus membershipStatus) {
        var profile = request.truck();
        Truck truck = new Truck();
        truck.setCompanyId(companyId);
        truck.setOwnerDriverId(driverId);
        truck.setTruckNumber(profile.truckNumber().trim());
        truck.setVin(profile.vin());
        truck.setMake(profile.make());
        truck.setModel(profile.model());
        truck.setModelYear(profile.modelYear());
        truck.setLicensePlate(profile.licensePlate());
        truck.setPlateState(profile.plateState());
        truck.setTruckType(profile.truckType());
        truck.setCapacityLbs(profile.capacityLbs());
        truck.setStatus(membershipStatus == MemberStatus.ACTIVE
                ? TruckStatus.AVAILABLE : TruckStatus.INACTIVE);
        return truckRepository.save(truck);
    }

    private CompanyRole toRole(CompanyApplicationType memberType) {
        return memberType == CompanyApplicationType.DISPATCHER
                ? CompanyRole.DISPATCHER : CompanyRole.DRIVER;
    }

    private TenantContext.Scope requireCompanyAdmin() {
        TenantContext.Scope scope = TenantContext.current()
                .orElseThrow(() -> new IllegalStateException("Tenant scope is not established"));
        boolean isAdmin = membershipRepository.existsByCompanyIdAndUserIdAndRoleInAndStatus(
                scope.companyId(), scope.userId(), List.of(CompanyRole.COMPANY_ADMIN), MemberStatus.ACTIVE);
        if (!isAdmin) {
            throw new AccessDeniedException("Only a company owner can create company members");
        }
        return scope;
    }
}
