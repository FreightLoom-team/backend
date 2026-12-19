package com.truckingsystem.service;

import com.truckingsystem.common.TenantContext;
import com.truckingsystem.entity.DriverStatus;
import com.truckingsystem.entity.EmploymentType;
import com.truckingsystem.entity.MemberStatus;
import com.truckingsystem.entity.TrailerStatus;
import com.truckingsystem.entity.TruckStatus;
import com.truckingsystem.pojo.DriverRequest;
import com.truckingsystem.pojo.TrailerRequest;
import com.truckingsystem.pojo.TruckRequest;
import com.truckingsystem.repository.CompanyMembershipRepository;
import com.truckingsystem.repository.DriverRepository;
import com.truckingsystem.repository.TrailerRepository;
import com.truckingsystem.repository.TruckRepository;
import com.truckingsystem.security.TenantDatabaseContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class FleetAssetServiceTest {
    private final TruckRepository trucks = mock(TruckRepository.class);
    private final DriverRepository drivers = mock(DriverRepository.class);
    private final TrailerRepository trailers = mock(TrailerRepository.class);
    private final CompanyMembershipRepository memberships = mock(CompanyMembershipRepository.class);
    private final TenantDatabaseContext tenantDatabaseContext = mock(TenantDatabaseContext.class);
    private final FleetAssetService service =
            new FleetAssetService(trucks, drivers, trailers, memberships, tenantDatabaseContext);

    @AfterEach
    void clearTenantScope() {
        TenantContext.clear();
    }

    @Test
    void createsTruckUnderVerifiedCompanyAndUsesAvailableStatusByDefault() {
        UUID companyId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        TenantContext.set(companyId, userId);
        when(memberships.existsByCompanyIdAndUserIdAndRoleInAndStatus(
                eq(companyId), eq(userId), any(), eq(MemberStatus.ACTIVE))).thenReturn(true);
        when(trucks.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        var truck = service.createTruck(new TruckRequest(
                "T-100", null, "Freightliner", "Cascadia", (short) 2024,
                "ABC123", "CA", "TRACTOR", null, null));

        assertEquals(companyId, truck.getCompanyId());
        assertEquals(TruckStatus.AVAILABLE, truck.getStatus());
        verify(tenantDatabaseContext).activate(companyId);
    }

    @Test
    void createsDriverWithDefaultEmploymentAndActiveStatus() {
        UUID companyId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        TenantContext.set(companyId, userId);
        when(memberships.existsByCompanyIdAndUserIdAndRoleInAndStatus(
                eq(companyId), eq(userId), any(), eq(MemberStatus.ACTIVE))).thenReturn(true);
        when(drivers.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        var driver = service.createDriver(new DriverRequest(
                "D-100", "Casey", "Driver", null, null, null, null, null,
                null, null, null, null, null, null, null));

        assertEquals(companyId, driver.getCompanyId());
        assertEquals("US", driver.getLicenseCountry());
        assertEquals(EmploymentType.COMPANY, driver.getEmploymentType());
        assertEquals(DriverStatus.ACTIVE, driver.getStatus());
    }

    @Test
    void createsTrailerUnderVerifiedCompanyAndUsesAvailableStatusByDefault() {
        UUID companyId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        TenantContext.set(companyId, userId);
        when(memberships.existsByCompanyIdAndUserIdAndRoleInAndStatus(
                eq(companyId), eq(userId), any(), eq(MemberStatus.ACTIVE))).thenReturn(true);
        when(trailers.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        var trailer = service.createTrailer(new TrailerRequest(
                "TRL-100", null, "DRY_VAN", "ABC123", "CA", null, null));

        assertEquals(companyId, trailer.getCompanyId());
        assertEquals("TRL-100", trailer.getTrailerNumber());
        assertEquals(TrailerStatus.AVAILABLE, trailer.getStatus());
        verify(tenantDatabaseContext).activate(companyId);
    }

    @Test
    void rejectsAssetWritesFromNonManagerMembers() {
        UUID companyId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        TenantContext.set(companyId, userId);
        when(memberships.existsByCompanyIdAndUserIdAndRoleInAndStatus(
                eq(companyId), eq(userId), any(), eq(MemberStatus.ACTIVE))).thenReturn(false);

        assertThrows(AccessDeniedException.class, () -> service.createTruck(new TruckRequest(
                "T-100", null, null, null, null, null, null, null, null, null)));

        verify(trucks, org.mockito.Mockito.never()).save(any());
        verify(trailers, org.mockito.Mockito.never()).save(any());
    }
}
