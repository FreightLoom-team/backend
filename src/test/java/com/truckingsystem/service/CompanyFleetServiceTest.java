package com.truckingsystem.service;

import com.truckingsystem.common.ResourceNotFoundException;
import com.truckingsystem.common.TenantContext;
import com.truckingsystem.entity.Company;
import com.truckingsystem.entity.CompanyStatus;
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
import com.truckingsystem.repository.CompanyMembershipRepository;
import com.truckingsystem.repository.CompanyRepository;
import com.truckingsystem.repository.DriverRepository;
import com.truckingsystem.repository.TrailerRepository;
import com.truckingsystem.repository.TruckRepository;
import com.truckingsystem.repository.UserAccountRepository;
import com.truckingsystem.security.TenantDatabaseContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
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
    private final CompanyMembershipRepository memberships = mock(CompanyMembershipRepository.class);
    private final UserAccountRepository users = mock(UserAccountRepository.class);
    private final CompanyFleetService service =
            new CompanyFleetService(
                    companies, drivers, trucks, trailers, tenantDatabaseContext, memberships, users);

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

    @Test
    void returnsActiveTeamAndTrucksForCompanyNameAndStateWithoutSensitiveLicenseDetails() {
        UUID companyId = UUID.randomUUID();
        UUID driverUserId = UUID.randomUUID();
        UUID dispatcherUserId = UUID.randomUUID();
        TenantContext.set(companyId, UUID.randomUUID());
        Company company = new Company();
        company.setId(companyId);
        company.setLegalName("Haul Company LLC");
        company.setDisplayName("Haul Co.");
        company.setStateProvince("California");
        when(companies.findActiveByIdAndNameAndState(
                companyId, CompanyStatus.ACTIVE, "Haul Co.", "California"))
                .thenReturn(Optional.of(company));

        CompanyMembership driverMembership = membership(companyId, driverUserId, CompanyRole.DRIVER);
        CompanyMembership dispatcherMembership = membership(companyId, dispatcherUserId, CompanyRole.DISPATCHER);
        when(memberships.findAllByCompanyIdAndRoleAndStatus(companyId, CompanyRole.DRIVER, MemberStatus.ACTIVE))
                .thenReturn(List.of(driverMembership));
        when(memberships.findAllByCompanyIdAndRoleAndStatus(companyId, CompanyRole.DISPATCHER, MemberStatus.ACTIVE))
                .thenReturn(List.of(dispatcherMembership));

        UserAccount driverUser = user(driverUserId, "Casey", "Driver");
        UserAccount dispatcherUser = user(dispatcherUserId, "Dee", "Dispatcher");
        when(users.findAllById(org.mockito.ArgumentMatchers.anyCollection()))
                .thenReturn(List.of(driverUser, dispatcherUser));

        Driver driver = new Driver();
        driver.setId(UUID.randomUUID());
        driver.setUserId(driverUserId);
        driver.setDriverCode("DRV-001");
        driver.setFirstName("Casey");
        driver.setLastName("Driver");
        driver.setEmploymentType(EmploymentType.CONTRACTOR);
        driver.setStatus(DriverStatus.ACTIVE);
        driver.setLicenseNumber("PRIVATE-LICENSE");
        when(drivers.findAllByCompanyIdOrderByLastNameAscFirstNameAsc(companyId)).thenReturn(List.of(driver));

        Truck truck = new Truck();
        truck.setId(UUID.randomUUID());
        truck.setTruckNumber("TRK-1");
        truck.setMake("Freightliner");
        truck.setModel("Cascadia");
        truck.setModelYear((short) 2022);
        truck.setStatus(TruckStatus.AVAILABLE);
        truck.setVin("PRIVATE-VIN-1234567");
        when(trucks.findAllByCompanyIdOrderByTruckNumber(companyId)).thenReturn(List.of(truck));

        var response = service.getCompanyInformation(" Haul Co. ", " California ");

        assertEquals(companyId, response.companyId());
        assertEquals("California", response.stateProvince());
        assertEquals(1, response.drivers().size());
        assertEquals("DRV-001", response.drivers().getFirst().driverCode());
        assertEquals(EmploymentType.CONTRACTOR, response.drivers().getFirst().employmentType());
        assertEquals(1, response.dispatchers().size());
        assertEquals("Dee", response.dispatchers().getFirst().firstName());
        assertEquals(1, response.trucks().size());
        assertEquals("TRK-1", response.trucks().getFirst().truckNumber());
        assertFalse(response.drivers().getFirst().toString().contains("PRIVATE-LICENSE"));
        assertFalse(response.trucks().getFirst().toString().contains("PRIVATE-VIN"));
    }

    private CompanyMembership membership(UUID companyId, UUID userId, CompanyRole role) {
        CompanyMembership membership = new CompanyMembership();
        membership.setCompanyId(companyId);
        membership.setUserId(userId);
        membership.setRole(role);
        membership.setStatus(MemberStatus.ACTIVE);
        return membership;
    }

    private UserAccount user(UUID id, String firstName, String lastName) {
        UserAccount user = new UserAccount();
        user.setId(id);
        user.setFirstName(firstName);
        user.setLastName(lastName);
        user.setEmail(firstName.toLowerCase() + "@example.com");
        user.setStatus(UserStatus.ACTIVE);
        return user;
    }
}
