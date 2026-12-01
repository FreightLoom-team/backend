package com.truckingsystem.service;

import com.truckingsystem.common.InvalidLoadAssignmentException;
import com.truckingsystem.common.TenantContext;
import com.truckingsystem.entity.AssignmentStatus;
import com.truckingsystem.entity.Driver;
import com.truckingsystem.entity.DriverStatus;
import com.truckingsystem.entity.Load;
import com.truckingsystem.entity.LoadStatus;
import com.truckingsystem.entity.MemberStatus;
import com.truckingsystem.entity.Truck;
import com.truckingsystem.entity.TruckStatus;
import com.truckingsystem.pojo.AssignLoadRequest;
import com.truckingsystem.repository.CompanyMembershipRepository;
import com.truckingsystem.repository.DriverRepository;
import com.truckingsystem.repository.LoadAssignmentRepository;
import com.truckingsystem.repository.LoadRepository;
import com.truckingsystem.repository.TruckRepository;
import com.truckingsystem.security.TenantDatabaseContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class LoadAssignmentServiceTest {
    private final LoadRepository loads = mock(LoadRepository.class);
    private final LoadAssignmentRepository assignments = mock(LoadAssignmentRepository.class);
    private final DriverRepository drivers = mock(DriverRepository.class);
    private final TruckRepository trucks = mock(TruckRepository.class);
    private final CompanyMembershipRepository memberships = mock(CompanyMembershipRepository.class);
    private final TenantDatabaseContext tenantDatabaseContext = mock(TenantDatabaseContext.class);
    private final LoadStatusService loadStatusService = mock(LoadStatusService.class);
    private final LoadAssignmentService service = new LoadAssignmentService(
            loads, assignments, drivers, trucks, memberships, tenantDatabaseContext, loadStatusService);

    @AfterEach
    void clearTenantScope() {
        TenantContext.clear();
    }

    @Test
    void assignsAcceptedLoadToActiveDriverAndAvailableTruck() {
        UUID companyId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        UUID loadId = UUID.randomUUID();
        UUID driverId = UUID.randomUUID();
        UUID truckId = UUID.randomUUID();
        TenantContext.set(companyId, userId);
        when(memberships.existsByCompanyIdAndUserIdAndRoleInAndStatus(
                eq(companyId), eq(userId), any(), eq(MemberStatus.ACTIVE))).thenReturn(true);
        Load load = new Load();
        load.setId(loadId);
        load.setCompanyId(companyId);
        load.setStatus(LoadStatus.ACCEPTED);
        when(loads.findByIdAndCompanyIdForUpdate(loadId, companyId)).thenReturn(Optional.of(load));
        Driver driver = new Driver();
        driver.setId(driverId);
        driver.setStatus(DriverStatus.ACTIVE);
        when(drivers.findByIdAndCompanyIdForUpdate(driverId, companyId)).thenReturn(Optional.of(driver));
        when(assignments.existsByCompanyIdAndDriverIdAndStatus(
                companyId, driverId, AssignmentStatus.ACTIVE)).thenReturn(false);
        Truck truck = new Truck();
        truck.setId(truckId);
        truck.setStatus(TruckStatus.AVAILABLE);
        when(trucks.findByIdAndCompanyIdForUpdate(truckId, companyId)).thenReturn(Optional.of(truck));
        when(assignments.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        var assignment = service.assignLoad(loadId, new AssignLoadRequest(driverId, truckId, "Dispatch"));

        assertEquals(companyId, assignment.getCompanyId());
        assertEquals(loadId, assignment.getLoadId());
        assertEquals(driverId, assignment.getDriverId());
        assertEquals(truckId, assignment.getTruckId());
        assertEquals(userId, assignment.getAssignedByUserId());
        assertEquals(AssignmentStatus.ACTIVE, assignment.getStatus());
        assertEquals(TruckStatus.ASSIGNED, truck.getStatus());
        verify(trucks).save(truck);
        verify(loadStatusService).changeStatus(loadId, LoadStatus.ASSIGNED, "Dispatch");
    }

    @Test
    void refusesToAssignUnavailableTruck() {
        UUID companyId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        UUID loadId = UUID.randomUUID();
        UUID driverId = UUID.randomUUID();
        UUID truckId = UUID.randomUUID();
        TenantContext.set(companyId, userId);
        when(memberships.existsByCompanyIdAndUserIdAndRoleInAndStatus(
                eq(companyId), eq(userId), any(), eq(MemberStatus.ACTIVE))).thenReturn(true);
        Load load = new Load();
        load.setId(loadId);
        load.setStatus(LoadStatus.ACCEPTED);
        when(loads.findByIdAndCompanyIdForUpdate(loadId, companyId)).thenReturn(Optional.of(load));
        Driver driver = new Driver();
        driver.setId(driverId);
        driver.setStatus(DriverStatus.ACTIVE);
        when(drivers.findByIdAndCompanyIdForUpdate(driverId, companyId)).thenReturn(Optional.of(driver));
        when(assignments.existsByCompanyIdAndDriverIdAndStatus(
                companyId, driverId, AssignmentStatus.ACTIVE)).thenReturn(false);
        Truck truck = new Truck();
        truck.setId(truckId);
        truck.setStatus(TruckStatus.IN_MAINTENANCE);
        when(trucks.findByIdAndCompanyIdForUpdate(truckId, companyId)).thenReturn(Optional.of(truck));

        assertThrows(InvalidLoadAssignmentException.class,
                () -> service.assignLoad(loadId, new AssignLoadRequest(driverId, truckId, null)));

        verify(assignments, never()).save(any());
        verify(loadStatusService, never()).changeStatus(any(), any(), any());
    }
}
