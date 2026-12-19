package com.truckingsystem.service;

import com.truckingsystem.common.ResourceNotFoundException;
import com.truckingsystem.common.TenantContext;
import com.truckingsystem.entity.CompanyRole;
import com.truckingsystem.entity.Driver;
import com.truckingsystem.entity.DriverStatus;
import com.truckingsystem.entity.EmploymentType;
import com.truckingsystem.entity.MemberStatus;
import com.truckingsystem.entity.Truck;
import com.truckingsystem.entity.TruckStatus;
import com.truckingsystem.entity.Trailer;
import com.truckingsystem.entity.TrailerStatus;
import com.truckingsystem.pojo.DriverRequest;
import com.truckingsystem.pojo.TrailerRequest;
import com.truckingsystem.pojo.TruckRequest;
import com.truckingsystem.repository.CompanyMembershipRepository;
import com.truckingsystem.repository.DriverRepository;
import com.truckingsystem.repository.TrailerRepository;
import com.truckingsystem.repository.TruckRepository;
import com.truckingsystem.security.TenantDatabaseContext;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;

import java.util.List;
import java.util.UUID;

@Service
@Validated
public class FleetAssetService {
    private static final List<CompanyRole> ASSET_MANAGER_ROLES =
            List.of(CompanyRole.COMPANY_ADMIN, CompanyRole.FLEET_MANAGER);

    private final TruckRepository truckRepository;
    private final DriverRepository driverRepository;
    private final TrailerRepository trailerRepository;
    private final CompanyMembershipRepository membershipRepository;
    private final TenantDatabaseContext tenantDatabaseContext;

    public FleetAssetService(
            TruckRepository truckRepository,
            DriverRepository driverRepository,
            TrailerRepository trailerRepository,
            CompanyMembershipRepository membershipRepository,
            TenantDatabaseContext tenantDatabaseContext) {
        this.truckRepository = truckRepository;
        this.driverRepository = driverRepository;
        this.trailerRepository = trailerRepository;
        this.membershipRepository = membershipRepository;
        this.tenantDatabaseContext = tenantDatabaseContext;
    }

    @Transactional(readOnly = true)
    public List<Truck> listTrucks() {
        TenantContext.Scope scope = scope();
        tenantDatabaseContext.activate(scope.companyId());
        return truckRepository.findAllByCompanyIdOrderByTruckNumber(scope.companyId());
    }

    @Transactional(readOnly = true)
    public Truck getTruck(UUID truckId) {
        TenantContext.Scope scope = scope();
        tenantDatabaseContext.activate(scope.companyId());
        return truckRepository.findByIdAndCompanyId(truckId, scope.companyId())
                .orElseThrow(() -> new ResourceNotFoundException("Truck not found"));
    }

    @Transactional
    public Truck createTruck(TruckRequest request) {
        TenantContext.Scope scope = authorizeAssetManagement();
        Truck truck = new Truck();
        truck.setCompanyId(scope.companyId());
        applyTruckRequest(truck, request);
        return truckRepository.save(truck);
    }

    @Transactional
    public Truck updateTruck(UUID truckId, TruckRequest request) {
        TenantContext.Scope scope = authorizeAssetManagement();
        Truck truck = truckRepository.findByIdAndCompanyId(truckId, scope.companyId())
                .orElseThrow(() -> new ResourceNotFoundException("Truck not found"));
        applyTruckRequest(truck, request);
        return truckRepository.save(truck);
    }

    @Transactional
    public Trailer createTrailer(TrailerRequest request) {
        TenantContext.Scope scope = authorizeAssetManagement();
        Trailer trailer = new Trailer();
        trailer.setCompanyId(scope.companyId());
        trailer.setTrailerNumber(request.trailerNumber().trim());
        trailer.setVin(request.vin());
        trailer.setTrailerType(request.trailerType());
        trailer.setLicensePlate(request.licensePlate());
        trailer.setPlateState(request.plateState());
        trailer.setCapacityLbs(request.capacityLbs());
        trailer.setStatus(request.status() == null ? TrailerStatus.AVAILABLE : request.status());
        return trailerRepository.save(trailer);
    }

    @Transactional(readOnly = true)
    public List<Driver> listDrivers() {
        TenantContext.Scope scope = scope();
        tenantDatabaseContext.activate(scope.companyId());
        return driverRepository.findAllByCompanyIdOrderByLastNameAscFirstNameAsc(scope.companyId());
    }

    @Transactional(readOnly = true)
    public Driver getDriver(UUID driverId) {
        TenantContext.Scope scope = scope();
        tenantDatabaseContext.activate(scope.companyId());
        return driverRepository.findByIdAndCompanyId(driverId, scope.companyId())
                .orElseThrow(() -> new ResourceNotFoundException("Driver not found"));
    }

    @Transactional
    public Driver createDriver(DriverRequest request) {
        TenantContext.Scope scope = authorizeAssetManagement();
        Driver driver = new Driver();
        driver.setCompanyId(scope.companyId());
        applyDriverRequest(driver, request);
        return driverRepository.save(driver);
    }

    @Transactional
    public Driver updateDriver(UUID driverId, DriverRequest request) {
        TenantContext.Scope scope = authorizeAssetManagement();
        Driver driver = driverRepository.findByIdAndCompanyId(driverId, scope.companyId())
                .orElseThrow(() -> new ResourceNotFoundException("Driver not found"));
        applyDriverRequest(driver, request);
        return driverRepository.save(driver);
    }

    private TenantContext.Scope authorizeAssetManagement() {
        TenantContext.Scope scope = scope();
        tenantDatabaseContext.activate(scope.companyId());
        boolean canManageAssets = membershipRepository
                .existsByCompanyIdAndUserIdAndRoleInAndStatus(
                        scope.companyId(), scope.userId(), ASSET_MANAGER_ROLES, MemberStatus.ACTIVE);
        if (!canManageAssets) {
            throw new AccessDeniedException("Only company administrators and fleet managers can manage assets");
        }
        return scope;
    }

    private TenantContext.Scope scope() {
        return TenantContext.current()
                .orElseThrow(() -> new IllegalStateException("Tenant scope is not established"));
    }

    private void applyTruckRequest(Truck truck, TruckRequest request) {
        truck.setTruckNumber(request.truckNumber().trim());
        truck.setVin(request.vin());
        truck.setMake(request.make());
        truck.setModel(request.model());
        truck.setModelYear(request.modelYear());
        truck.setLicensePlate(request.licensePlate());
        truck.setPlateState(request.plateState());
        truck.setTruckType(request.truckType());
        truck.setCapacityLbs(request.capacityLbs());
        truck.setStatus(request.status() == null ? TruckStatus.AVAILABLE : request.status());
    }

    private void applyDriverRequest(Driver driver, DriverRequest request) {
        if (request.userId() != null
                && !membershipRepository.existsByCompanyIdAndUserIdAndRoleInAndStatus(
                        driver.getCompanyId(), request.userId(), List.of(CompanyRole.DRIVER), MemberStatus.ACTIVE)) {
            throw new AccessDeniedException("The linked account must be an active driver in this company");
        }
        driver.setUserId(request.userId());
        driver.setDriverCode(request.driverCode().trim());
        driver.setFirstName(request.firstName().trim());
        driver.setLastName(request.lastName().trim());
        driver.setPhone(request.phone());
        driver.setEmail(request.email());
        driver.setLicenseNumber(request.licenseNumber());
        driver.setLicenseState(request.licenseState());
        driver.setLicenseCountry(request.licenseCountry() == null ? "US" : request.licenseCountry());
        driver.setLicenseExpiryDate(request.licenseExpiryDate());
        driver.setDateOfBirth(request.dateOfBirth());
        driver.setEmploymentType(request.employmentType() == null
                ? EmploymentType.COMPANY
                : request.employmentType());
        driver.setStatus(request.status() == null ? DriverStatus.ACTIVE : request.status());
        driver.setEmergencyContact(request.emergencyContact());
        driver.setEmergencyPhone(request.emergencyPhone());
    }
}
