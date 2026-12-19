package com.truckingsystem.service;

import com.truckingsystem.common.ResourceNotFoundException;
import com.truckingsystem.common.TenantContext;
import com.truckingsystem.entity.CompanyStatus;
import com.truckingsystem.entity.CompanyRole;
import com.truckingsystem.entity.DriverStatus;
import com.truckingsystem.entity.MemberStatus;
import com.truckingsystem.entity.TruckStatus;
import com.truckingsystem.entity.UserAccount;
import com.truckingsystem.entity.UserStatus;
import com.truckingsystem.pojo.CompanyInformationResponse;
import com.truckingsystem.pojo.CompanyDriverSummary;
import com.truckingsystem.pojo.CompanyDispatcherSummary;
import com.truckingsystem.pojo.CompanyTruckSummary;
import com.truckingsystem.pojo.CompanyFleetResponse;
import com.truckingsystem.repository.CompanyMembershipRepository;
import com.truckingsystem.repository.CompanyRepository;
import com.truckingsystem.repository.DriverRepository;
import com.truckingsystem.repository.TrailerRepository;
import com.truckingsystem.repository.TruckRepository;
import com.truckingsystem.repository.UserAccountRepository;
import com.truckingsystem.security.TenantDatabaseContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class CompanyFleetService {
    private final CompanyRepository companyRepository;
    private final DriverRepository driverRepository;
    private final TruckRepository truckRepository;
    private final TrailerRepository trailerRepository;
    private final CompanyMembershipRepository membershipRepository;
    private final UserAccountRepository userAccountRepository;
    private final TenantDatabaseContext tenantDatabaseContext;

    public CompanyFleetService(
            CompanyRepository companyRepository,
            DriverRepository driverRepository,
            TruckRepository truckRepository,
            TrailerRepository trailerRepository,
            TenantDatabaseContext tenantDatabaseContext,
            CompanyMembershipRepository membershipRepository,
            UserAccountRepository userAccountRepository) {
        this.companyRepository = companyRepository;
        this.driverRepository = driverRepository;
        this.truckRepository = truckRepository;
        this.trailerRepository = trailerRepository;
        this.tenantDatabaseContext = tenantDatabaseContext;
        this.membershipRepository = membershipRepository;
        this.userAccountRepository = userAccountRepository;
    }

    @Transactional(readOnly = true)
    public CompanyFleetResponse getFleetByCompanyName(String companyName) {
        TenantContext.Scope scope = TenantContext.current()
                .orElseThrow(() -> new IllegalStateException("Tenant scope is not established"));
        tenantDatabaseContext.activate(scope.companyId());

        var company = companyRepository.findActiveByIdAndName(
                        scope.companyId(), CompanyStatus.ACTIVE, companyName.trim())
                .orElseThrow(() -> new ResourceNotFoundException("Company not found"));

        return new CompanyFleetResponse(
                company,
                driverRepository.findAllByCompanyIdOrderByLastNameAscFirstNameAsc(scope.companyId()),
                truckRepository.findAllByCompanyIdOrderByTruckNumber(scope.companyId()),
                trailerRepository.findAllByCompanyIdOrderByTrailerNumber(scope.companyId()));
    }

    @Transactional(readOnly = true)
    public CompanyInformationResponse getCompanyInformation(String companyName, String stateProvince) {
        TenantContext.Scope scope = TenantContext.current()
                .orElseThrow(() -> new IllegalStateException("Tenant scope is not established"));
        tenantDatabaseContext.activate(scope.companyId());

        var company = companyRepository.findActiveByIdAndNameAndState(
                        scope.companyId(), CompanyStatus.ACTIVE, companyName.trim(), stateProvince.trim())
                .orElseThrow(() -> new ResourceNotFoundException("Company not found"));

        List<UUID> driverUserIds = membershipRepository.findAllByCompanyIdAndRoleAndStatus(
                        scope.companyId(), CompanyRole.DRIVER, MemberStatus.ACTIVE)
                .stream()
                .map(com.truckingsystem.entity.CompanyMembership::getUserId)
                .toList();
        List<UUID> dispatcherUserIds = membershipRepository.findAllByCompanyIdAndRoleAndStatus(
                        scope.companyId(), CompanyRole.DISPATCHER, MemberStatus.ACTIVE)
                .stream()
                .map(com.truckingsystem.entity.CompanyMembership::getUserId)
                .toList();
        var usersById = userAccountRepository.findAllById(
                        java.util.stream.Stream.concat(driverUserIds.stream(), dispatcherUserIds.stream())
                                .distinct().toList())
                .stream()
                .filter(user -> user.getStatus() == UserStatus.ACTIVE)
                .collect(java.util.stream.Collectors.toMap(UserAccount::getId, user -> user));

        List<CompanyDriverSummary> drivers = driverRepository
                .findAllByCompanyIdOrderByLastNameAscFirstNameAsc(scope.companyId())
                .stream()
                .filter(driver -> driver.getStatus() == DriverStatus.ACTIVE)
                .filter(driver -> driver.getUserId() != null && usersById.containsKey(driver.getUserId()))
                .filter(driver -> driverUserIds.contains(driver.getUserId()))
                .map(driver -> new CompanyDriverSummary(
                        driver.getId(), driver.getUserId(), driver.getDriverCode(),
                        driver.getFirstName(), driver.getLastName(),
                        driver.getEmploymentType(), driver.getStatus()))
                .toList();

        List<CompanyDispatcherSummary> dispatchers = dispatcherUserIds.stream()
                .map(usersById::get)
                .filter(java.util.Objects::nonNull)
                .map(user -> new CompanyDispatcherSummary(
                        user.getId(), user.getFirstName(), user.getLastName(), user.getEmail()))
                .toList();

        List<CompanyTruckSummary> trucks = truckRepository
                .findAllByCompanyIdOrderByTruckNumber(scope.companyId())
                .stream()
                .filter(truck -> truck.getStatus() != TruckStatus.INACTIVE)
                .map(truck -> new CompanyTruckSummary(
                        truck.getId(), truck.getTruckNumber(), truck.getMake(), truck.getModel(),
                        truck.getModelYear(), truck.getTruckType(), truck.getStatus(), truck.getOwnerDriverId()))
                .toList();

        return new CompanyInformationResponse(
                company.getId(), company.getLegalName(), company.getDisplayName(),
                company.getEmail(), company.getPhone(), company.getWebsite(),
                company.getAddressLine1(), company.getAddressLine2(), company.getCity(),
                company.getStateProvince(), company.getPostalCode(), company.getCountryCode(),
                drivers, dispatchers, trucks);
    }
}
