package com.truckingsystem.service;

import com.truckingsystem.common.TenantContext;
import com.truckingsystem.entity.CompanyApplicationType;
import com.truckingsystem.entity.CompanyMembership;
import com.truckingsystem.entity.CompanyRole;
import com.truckingsystem.entity.Driver;
import com.truckingsystem.entity.EmploymentType;
import com.truckingsystem.entity.MemberStatus;
import com.truckingsystem.entity.Truck;
import com.truckingsystem.entity.UserAccount;
import com.truckingsystem.entity.UserStatus;
import com.truckingsystem.pojo.CompanyMemberCreateRequest;
import com.truckingsystem.pojo.DriverRequest;
import com.truckingsystem.pojo.TruckRequest;
import com.truckingsystem.repository.CompanyMembershipRepository;
import com.truckingsystem.repository.DriverRepository;
import com.truckingsystem.repository.TruckRepository;
import com.truckingsystem.repository.UserAccountRepository;
import com.truckingsystem.security.TenantDatabaseContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CompanyAdminMemberServiceTest {
    private final CompanyMembershipRepository memberships = mock(CompanyMembershipRepository.class);
    private final UserAccountRepository users = mock(UserAccountRepository.class);
    private final DriverRepository drivers = mock(DriverRepository.class);
    private final TruckRepository trucks = mock(TruckRepository.class);
    private final SupabaseAuthClient authClient = mock(SupabaseAuthClient.class);
    private final TenantDatabaseContext tenantDatabaseContext = mock(TenantDatabaseContext.class);
    private final CompanyAdminMemberService service = new CompanyAdminMemberService(
            memberships, users, drivers, trucks, authClient, tenantDatabaseContext);

    @AfterEach
    void clearTenantScope() {
        TenantContext.clear();
    }

    @Test
    void ownerCanInviteContractorAndCreateOwnedTruckForPendingMembership() {
        UUID companyId = UUID.randomUUID();
        UUID ownerId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        UUID driverId = UUID.randomUUID();
        UUID truckId = UUID.randomUUID();
        TenantContext.set(companyId, ownerId);
        when(memberships.existsByCompanyIdAndUserIdAndRoleInAndStatus(
                eq(companyId), eq(ownerId), anyCollection(), eq(MemberStatus.ACTIVE))).thenReturn(true);
        when(users.findByEmailIgnoreCase("driver@example.com")).thenReturn(Optional.empty());
        when(authClient.inviteUserByEmail(
                "driver@example.com", "Casey", "Driver", companyId, CompanyRole.DRIVER.name()))
                .thenReturn(new SupabaseAuthClient.SupabaseUser(
                        userId.toString(), "driver@example.com", null));
        when(users.saveAndFlush(any(UserAccount.class))).thenAnswer(invocation -> {
            UserAccount user = invocation.getArgument(0);
            user.setId(userId);
            return user;
        });
        when(memberships.findByCompanyIdAndUserId(companyId, userId)).thenReturn(Optional.empty());
        when(memberships.save(any(CompanyMembership.class))).thenAnswer(invocation -> {
            CompanyMembership membership = invocation.getArgument(0);
            membership.setId(UUID.randomUUID());
            return membership;
        });
        when(drivers.existsByCompanyIdAndDriverCode(companyId, "DRV-101")).thenReturn(false);
        when(trucks.existsByCompanyIdAndTruckNumber(companyId, "OWNER-TRUCK-1")).thenReturn(false);
        when(drivers.save(any(Driver.class))).thenAnswer(invocation -> {
            Driver driver = invocation.getArgument(0);
            driver.setId(driverId);
            return driver;
        });
        when(trucks.save(any(Truck.class))).thenAnswer(invocation -> {
            Truck truck = invocation.getArgument(0);
            truck.setId(truckId);
            return truck;
        });

        var response = service.create(new CompanyMemberCreateRequest(
                CompanyApplicationType.CONTRACTOR,
                "driver@example.com",
                "Casey",
                "Driver",
                "+15551234567",
                new DriverRequest(
                        "DRV-101", "Casey", "Driver", "+15551234567", "driver@example.com",
                        "D1234567", "CA", "US", null, null, EmploymentType.CONTRACTOR,
                        null, null, null, null),
                new TruckRequest(
                        "OWNER-TRUCK-1", null, "Freightliner", "Cascadia", (short) 2022,
                        "ABC1234", "CA", "TRACTOR", new BigDecimal("45000"), null)));

        assertTrue(response.invitationSent());
        assertEquals(MemberStatus.INVITED, response.membershipStatus());
        assertEquals(CompanyRole.DRIVER, response.role());
        assertEquals(userId, response.userId());
        assertEquals(driverId, response.driverId());
        assertEquals(truckId, response.truckId());
        var membershipCaptor = org.mockito.ArgumentCaptor.forClass(CompanyMembership.class);
        verify(memberships).save(membershipCaptor.capture());
        assertEquals(MemberStatus.INVITED, membershipCaptor.getValue().getStatus());
        var driverCaptor = org.mockito.ArgumentCaptor.forClass(Driver.class);
        verify(drivers).save(driverCaptor.capture());
        assertEquals(EmploymentType.CONTRACTOR, driverCaptor.getValue().getEmploymentType());
        var truckCaptor = org.mockito.ArgumentCaptor.forClass(Truck.class);
        verify(trucks).save(truckCaptor.capture());
        assertEquals(driverId, truckCaptor.getValue().getOwnerDriverId());
    }
}
