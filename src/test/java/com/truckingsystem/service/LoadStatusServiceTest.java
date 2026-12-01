package com.truckingsystem.service;

import com.truckingsystem.common.InvalidLoadTransitionException;
import com.truckingsystem.common.TenantContext;
import com.truckingsystem.entity.CompanyRole;
import com.truckingsystem.entity.Driver;
import com.truckingsystem.entity.Load;
import com.truckingsystem.entity.LoadAssignment;
import com.truckingsystem.entity.LoadEvent;
import com.truckingsystem.entity.LoadStatus;
import com.truckingsystem.entity.MemberStatus;
import com.truckingsystem.entity.AssignmentStatus;
import com.truckingsystem.entity.Truck;
import com.truckingsystem.entity.TruckStatus;
import com.truckingsystem.pojo.CreateLoadRequest;
import com.truckingsystem.repository.CompanyMembershipRepository;
import com.truckingsystem.repository.DriverRepository;
import com.truckingsystem.repository.LoadAssignmentRepository;
import com.truckingsystem.repository.LoadEventRepository;
import com.truckingsystem.repository.LoadRepository;
import com.truckingsystem.repository.TruckRepository;
import com.truckingsystem.security.TenantDatabaseContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;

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

class LoadStatusServiceTest {
    private final LoadRepository loads = mock(LoadRepository.class);
    private final LoadEventRepository events = mock(LoadEventRepository.class);
    private final CompanyMembershipRepository memberships = mock(CompanyMembershipRepository.class);
    private final DriverRepository drivers = mock(DriverRepository.class);
    private final LoadAssignmentRepository assignments = mock(LoadAssignmentRepository.class);
    private final TruckRepository trucks = mock(TruckRepository.class);
    private final TenantDatabaseContext tenantDatabaseContext = mock(TenantDatabaseContext.class);
    private final LoadStatusService service =
            new LoadStatusService(loads, events, memberships, drivers, assignments, trucks, tenantDatabaseContext);

    @AfterEach
    void clearTenantScope() {
        TenantContext.clear();
    }

    @Test
    void createsLoadInCurrentCompanyAndRecordsInitialEvent() {
        UUID companyId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        TenantContext.set(companyId, userId);
        when(memberships.existsByCompanyIdAndUserIdAndRoleInAndStatus(
                eq(companyId), eq(userId), any(), eq(MemberStatus.ACTIVE))).thenReturn(true);
        when(loads.save(any(Load.class))).thenAnswer(invocation -> {
            Load load = invocation.getArgument(0);
            load.setId(UUID.randomUUID());
            return load;
        });

        Load created = service.createLoad(new CreateLoadRequest(
                " LOAD-100 ", "Broker", "REF-1", null, "USD", "VAN",
                "Produce", null, null, null));

        assertEquals(companyId, created.getCompanyId());
        assertEquals("LOAD-100", created.getLoadNumber());
        assertEquals(userId, created.getCreatedByUserId());
        assertEquals(LoadStatus.DRAFT, created.getStatus());
        verify(events).save(any(LoadEvent.class));
        verify(tenantDatabaseContext).activate(companyId);
    }

    @Test
    void rejectsStatusChangeWhenCurrentStatusCannotTransitionToRequestedStatus() {
        UUID companyId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        UUID loadId = UUID.randomUUID();
        TenantContext.set(companyId, userId);
        when(memberships.existsByCompanyIdAndUserIdAndRoleInAndStatus(
                eq(companyId), eq(userId), any(), eq(MemberStatus.ACTIVE))).thenReturn(true);
        Load load = new Load();
        load.setId(loadId);
        load.setCompanyId(companyId);
        load.setStatus(LoadStatus.DRAFT);
        when(loads.findByIdAndCompanyIdForUpdate(loadId, companyId)).thenReturn(Optional.of(load));

        assertThrows(InvalidLoadTransitionException.class,
                () -> service.changeStatus(loadId, LoadStatus.DELIVERED, "Skipped dispatch steps"));

        verify(events, never()).save(any(LoadEvent.class));
    }

    @Test
    void completesActiveAssignmentAndReleasesTruckWhenLoadCompletes() {
        UUID companyId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        UUID loadId = UUID.randomUUID();
        UUID truckId = UUID.randomUUID();
        TenantContext.set(companyId, userId);
        when(memberships.existsByCompanyIdAndUserIdAndRoleInAndStatus(
                eq(companyId), eq(userId), any(), eq(MemberStatus.ACTIVE))).thenReturn(true);
        Load load = new Load();
        load.setId(loadId);
        load.setCompanyId(companyId);
        load.setStatus(LoadStatus.PENDING_REVIEW);
        when(loads.findByIdAndCompanyIdForUpdate(loadId, companyId)).thenReturn(Optional.of(load));
        when(loads.save(any(Load.class))).thenAnswer(invocation -> invocation.getArgument(0));
        LoadAssignment assignment = new LoadAssignment();
        assignment.setTruckId(truckId);
        assignment.setStatus(AssignmentStatus.ACTIVE);
        when(assignments.findByCompanyIdAndLoadIdAndStatusForUpdate(
                companyId, loadId, AssignmentStatus.ACTIVE)).thenReturn(Optional.of(assignment));
        Truck truck = new Truck();
        truck.setId(truckId);
        truck.setCompanyId(companyId);
        truck.setStatus(TruckStatus.ASSIGNED);
        when(trucks.findByIdAndCompanyIdForUpdate(truckId, companyId)).thenReturn(Optional.of(truck));

        service.changeStatus(loadId, LoadStatus.COMPLETED, "Delivered and approved");

        assertEquals(AssignmentStatus.COMPLETED, assignment.getStatus());
        assertEquals(TruckStatus.AVAILABLE, truck.getStatus());
        verify(assignments).save(assignment);
        verify(trucks).save(truck);
    }

    @Test
    void preventsUnprivilegedMemberFromCreatingLoads() {
        UUID companyId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        TenantContext.set(companyId, userId);
        when(memberships.existsByCompanyIdAndUserIdAndRoleInAndStatus(
                eq(companyId), eq(userId), any(), eq(MemberStatus.ACTIVE))).thenReturn(false);

        assertThrows(AccessDeniedException.class, () -> service.createLoad(new CreateLoadRequest(
                "LOAD-100", null, null, null, "USD", null, null, null, null, null)));

        verify(loads, never()).save(any(Load.class));
    }

    @Test
    void assignedDriverConfirmsPickupAndLoadBecomesPickedUp() {
        UUID companyId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        UUID loadId = UUID.randomUUID();
        UUID driverId = UUID.randomUUID();
        TenantContext.set(companyId, userId);

        Driver driver = new Driver();
        driver.setId(driverId);
        driver.setCompanyId(companyId);
        driver.setUserId(userId);
        when(drivers.findByCompanyIdAndUserId(companyId, userId)).thenReturn(Optional.of(driver));

        Load load = new Load();
        load.setId(loadId);
        load.setCompanyId(companyId);
        load.setStatus(LoadStatus.AT_PICKUP);
        when(loads.findByIdAndCompanyIdForUpdate(loadId, companyId)).thenReturn(Optional.of(load));
        when(assignments.findByCompanyIdAndLoadIdAndStatusForUpdate(
                companyId, loadId, AssignmentStatus.ACTIVE)).thenReturn(Optional.of(assignment(driverId)));
        when(loads.save(any(Load.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Load pickedUp = service.confirmPickup(loadId, "Freight secured");

        assertEquals(LoadStatus.PICKED_UP, pickedUp.getStatus());
        verify(events).save(any(LoadEvent.class));
    }

    @Test
    void refusesPickupConfirmationFromAnotherDriver() {
        UUID companyId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        UUID loadId = UUID.randomUUID();
        TenantContext.set(companyId, userId);

        Driver driver = new Driver();
        driver.setId(UUID.randomUUID());
        driver.setUserId(userId);
        when(drivers.findByCompanyIdAndUserId(companyId, userId)).thenReturn(Optional.of(driver));
        Load load = new Load();
        load.setId(loadId);
        load.setCompanyId(companyId);
        load.setStatus(LoadStatus.AT_PICKUP);
        when(loads.findByIdAndCompanyIdForUpdate(loadId, companyId)).thenReturn(Optional.of(load));
        when(assignments.findByCompanyIdAndLoadIdAndStatusForUpdate(
                companyId, loadId, AssignmentStatus.ACTIVE)).thenReturn(Optional.of(assignment(UUID.randomUUID())));

        assertThrows(AccessDeniedException.class, () -> service.confirmPickup(loadId, null));
        verify(events, never()).save(any(LoadEvent.class));
    }

    private LoadAssignment assignment(UUID driverId) {
        LoadAssignment assignment = new LoadAssignment();
        assignment.setDriverId(driverId);
        assignment.setStatus(AssignmentStatus.ACTIVE);
        return assignment;
    }
}
