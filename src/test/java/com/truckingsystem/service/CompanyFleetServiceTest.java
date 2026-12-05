package com.truckingsystem.service;

import com.truckingsystem.common.ResourceNotFoundException;
import com.truckingsystem.common.TenantContext;
import com.truckingsystem.entity.Company;
import com.truckingsystem.entity.CompanyStatus;
import com.truckingsystem.repository.CompanyRepository;
import com.truckingsystem.repository.DriverRepository;
import com.truckingsystem.repository.TrailerRepository;
import com.truckingsystem.repository.TruckRepository;
import com.truckingsystem.security.TenantDatabaseContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CompanyFleetServiceTest {
    private final CompanyRepository companies = mock(CompanyRepository.class);
    private final DriverRepository drivers = mock(DriverRepository.class);
    private final TruckRepository trucks = mock(TruckRepository.class);
    private final TrailerRepository trailers = mock(TrailerRepository.class);
    private final TenantDatabaseContext tenantDatabaseContext = mock(TenantDatabaseContext.class);
    private final CompanyFleetService service =
            new CompanyFleetService(companies, drivers, trucks, trailers, tenantDatabaseContext);

    @AfterEach
    void clearTenantScope() {
        TenantContext.clear();
    }

    @Test
    void returnsCompanyAndAssetsOnlyForCurrentTenant() {
        UUID companyId = UUID.randomUUID();
        TenantContext.set(companyId, UUID.randomUUID());
        Company company = new Company();
        company.setId(companyId);
        company.setLegalName("Haul Co.");
        when(companies.findActiveByIdAndName(companyId, CompanyStatus.ACTIVE, "Haul Co."))
                .thenReturn(Optional.of(company));

        var response = service.getFleetByCompanyName(" Haul Co. ");

        assertEquals(company, response.company());
        verify(tenantDatabaseContext).activate(companyId);
        verify(drivers).findAllByCompanyIdOrderByLastNameAscFirstNameAsc(companyId);
        verify(trucks).findAllByCompanyIdOrderByTruckNumber(companyId);
        verify(trailers).findAllByCompanyIdOrderByTrailerNumber(companyId);
    }

    @Test
    void doesNotResolveCompanyNameOutsideCurrentTenant() {
        UUID companyId = UUID.randomUUID();
        TenantContext.set(companyId, UUID.randomUUID());
        when(companies.findActiveByIdAndName(companyId, CompanyStatus.ACTIVE, "Other Co."))
                .thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> service.getFleetByCompanyName("Other Co."));

        verify(drivers, org.mockito.Mockito.never())
                .findAllByCompanyIdOrderByLastNameAscFirstNameAsc(companyId);
        verify(trucks, org.mockito.Mockito.never()).findAllByCompanyIdOrderByTruckNumber(companyId);
        verify(trailers, org.mockito.Mockito.never()).findAllByCompanyIdOrderByTrailerNumber(companyId);
    }
}
