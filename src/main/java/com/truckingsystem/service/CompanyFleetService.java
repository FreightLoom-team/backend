package com.truckingsystem.service;

import com.truckingsystem.common.ResourceNotFoundException;
import com.truckingsystem.common.TenantContext;
import com.truckingsystem.entity.CompanyStatus;
import com.truckingsystem.pojo.CompanyFleetResponse;
import com.truckingsystem.repository.CompanyRepository;
import com.truckingsystem.repository.DriverRepository;
import com.truckingsystem.repository.TrailerRepository;
import com.truckingsystem.repository.TruckRepository;
import com.truckingsystem.security.TenantDatabaseContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CompanyFleetService {
    private final CompanyRepository companyRepository;
    private final DriverRepository driverRepository;
    private final TruckRepository truckRepository;
    private final TrailerRepository trailerRepository;
    private final TenantDatabaseContext tenantDatabaseContext;

    public CompanyFleetService(
            CompanyRepository companyRepository,
            DriverRepository driverRepository,
            TruckRepository truckRepository,
            TrailerRepository trailerRepository,
            TenantDatabaseContext tenantDatabaseContext) {
        this.companyRepository = companyRepository;
        this.driverRepository = driverRepository;
        this.truckRepository = truckRepository;
        this.trailerRepository = trailerRepository;
        this.tenantDatabaseContext = tenantDatabaseContext;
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
}
