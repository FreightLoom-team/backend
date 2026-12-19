package com.truckingsystem.service;

import com.truckingsystem.common.TenantContext;
import com.truckingsystem.entity.CompanyMembership;
import com.truckingsystem.entity.CompanyRole;
import com.truckingsystem.entity.Company;
import com.truckingsystem.entity.CompanyStatus;
import com.truckingsystem.entity.Driver;
import com.truckingsystem.entity.DriverStatus;
import com.truckingsystem.entity.Truck;
import com.truckingsystem.entity.TruckStatus;
import com.truckingsystem.entity.MemberStatus;
import com.truckingsystem.entity.UserAccount;
import com.truckingsystem.entity.UserStatus;
import com.truckingsystem.pojo.PendingMembershipResponse;
import com.truckingsystem.repository.CompanyMembershipRepository;
import com.truckingsystem.repository.CompanyRepository;
import com.truckingsystem.repository.DriverRepository;
import com.truckingsystem.repository.TruckRepository;
import com.truckingsystem.repository.UserAccountRepository;
import com.truckingsystem.security.TenantDatabaseContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;

import java.util.Optional;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CompanyMembershipServiceTest {
    private final CompanyMembershipRepository memberships = mock(CompanyMembershipRepository.class);
    private final UserAccountRepository users = mock(UserAccountRepository.class);
    private final TenantDatabaseContext tenantDatabaseContext = mock(TenantDatabaseContext.class);
    private final CompanyRepository companies = mock(CompanyRepository.class);
    private final DriverRepository drivers = mock(DriverRepository.class);
    private final TruckRepository trucks = mock(TruckRepository.class);
    private final CompanyMembershipService service =
            new CompanyMembershipService(memberships, users, tenantDatabaseContext, companies, drivers, trucks);

    @AfterEach
    void clearTenantContext() {
        TenantContext.clear();
    }

    @Test
    void activatesInvitationOnlyWithinVerifiedCompanyForAdmin() {
        UUID companyId = UUID.randomUUID();
        UUID adminId = UUID.randomUUID();
        UUID invitedId = UUID.randomUUID();
        TenantContext.set(companyId, adminId);
        CompanyMembership invitation = new CompanyMembership();
        invitation.setId(invitedId);
        invitation.setCompanyId(companyId);
        invitation.setStatus(MemberStatus.INVITED);

        when(memberships.existsByCompanyIdAndUserIdAndRoleInAndStatus(
                eq(companyId), eq(adminId), any(), eq(MemberStatus.ACTIVE))).thenReturn(true);
        when(memberships.findByIdAndCompanyId(invitedId, companyId))
                .thenReturn(Optional.of(invitation));
        when(memberships.save(invitation)).thenReturn(invitation);

        service.activateInvitation(invitedId);

        assertEquals(MemberStatus.ACTIVE, invitation.getStatus());
        verify(memberships).findByIdAndCompanyId(invitedId, companyId);
        verify(memberships).save(invitation);
    }

    @Test
    void deniesNonAdminBeforeLookingUpMembership() {
        UUID companyId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        UUID invitedId = UUID.randomUUID();
        TenantContext.set(companyId, userId);
        when(memberships.existsByCompanyIdAndUserIdAndRoleInAndStatus(
                eq(companyId), eq(userId), any(), eq(MemberStatus.ACTIVE))).thenReturn(false);

        assertThrows(AccessDeniedException.class, () -> service.activateInvitation(invitedId));

        verify(memberships, never()).findByIdAndCompanyId(invitedId, companyId);
        verify(memberships, never()).save(any(CompanyMembership.class));
    }

    @Test
    void listsPendingMembershipsOnlyForCompanyManagers() {
        UUID companyId = UUID.randomUUID();
        UUID adminId = UUID.randomUUID();
        TenantContext.set(companyId, adminId);
        CompanyMembership pending = new CompanyMembership();
        UUID userId = UUID.randomUUID();
        pending.setId(UUID.randomUUID());
        pending.setCompanyId(companyId);
        pending.setUserId(userId);
        pending.setRole(CompanyRole.DRIVER);
        pending.setStatus(MemberStatus.INVITED);
        UserAccount user = new UserAccount();
        user.setId(userId);
        user.setFirstName("Taylor");
        user.setLastName("Driver");
        user.setEmail("driver@example.com");
        when(memberships.existsByCompanyIdAndUserIdAndRoleInAndStatus(
                eq(companyId), eq(adminId), any(), eq(MemberStatus.ACTIVE))).thenReturn(true);
        when(memberships.findAllByCompanyIdAndStatusOrderByCreatedAtAsc(
                companyId, MemberStatus.INVITED)).thenReturn(List.of(pending));
        when(users.findAllById(List.of(userId))).thenReturn(List.of(user));

        assertEquals(List.of(new PendingMembershipResponse(
                pending.getId(), companyId, userId, "Taylor", "Driver",
                "driver@example.com", CompanyRole.DRIVER, null)), service.listPendingMemberships());
    }

    @Test
    void invitedUserCanAcceptOnlyTheirOwnCompanyInvitation() {
        UUID companyId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        TenantContext.clear();
        UserAccount user = new UserAccount();
        user.setId(userId);
        user.setStatus(UserStatus.ACTIVE);
        Company company = new Company();
        company.setId(companyId);
        CompanyMembership invitation = new CompanyMembership();
        invitation.setUserId(userId);
        invitation.setCompanyId(companyId);
        invitation.setRole(CompanyRole.DRIVER);
        invitation.setStatus(MemberStatus.INVITED);
        Driver driver = new Driver();
        driver.setId(UUID.randomUUID());
        driver.setStatus(DriverStatus.INACTIVE);
        Truck truck = new Truck();
        truck.setStatus(TruckStatus.INACTIVE);
        when(users.findByExternalSubjectAndStatus("subject", UserStatus.ACTIVE))
                .thenReturn(Optional.of(user));
        when(companies.findByIdAndStatus(companyId, CompanyStatus.ACTIVE)).thenReturn(Optional.of(company));
        when(memberships.findByCompanyIdAndUserId(companyId, userId)).thenReturn(Optional.of(invitation));
        when(drivers.findByCompanyIdAndUserId(companyId, userId)).thenReturn(Optional.of(driver));
        when(trucks.findAllByCompanyIdAndOwnerDriverId(companyId, driver.getId())).thenReturn(List.of(truck));

        service.acceptInvitation("subject", companyId);

        assertEquals(MemberStatus.ACTIVE, invitation.getStatus());
        assertEquals(DriverStatus.ACTIVE, driver.getStatus());
        assertEquals(TruckStatus.AVAILABLE, truck.getStatus());
        verify(tenantDatabaseContext).activate(companyId);
        verify(memberships).save(invitation);
        verify(drivers).save(driver);
        verify(trucks).save(truck);
    }
}
