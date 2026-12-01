package com.truckingsystem.service;

import com.truckingsystem.common.InvalidMembershipStateException;
import com.truckingsystem.entity.Company;
import com.truckingsystem.entity.CompanyMembership;
import com.truckingsystem.entity.CompanyRole;
import com.truckingsystem.entity.CompanyStatus;
import com.truckingsystem.entity.MemberStatus;
import com.truckingsystem.entity.UserAccount;
import com.truckingsystem.entity.UserStatus;
import com.truckingsystem.pojo.CreateCompanyRequest;
import com.truckingsystem.pojo.JoinCompanyRequest;
import com.truckingsystem.repository.CompanyMembershipRepository;
import com.truckingsystem.repository.CompanyRepository;
import com.truckingsystem.repository.UserAccountRepository;
import com.truckingsystem.security.TenantDatabaseContext;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CompanyOnboardingServiceTest {
    private final UserAccountRepository users = mock(UserAccountRepository.class);
    private final CompanyRepository companies = mock(CompanyRepository.class);
    private final CompanyMembershipRepository memberships = mock(CompanyMembershipRepository.class);
    private final TenantDatabaseContext tenantDatabaseContext = mock(TenantDatabaseContext.class);
    private final CompanyOnboardingService service = new CompanyOnboardingService(
            users, companies, memberships, tenantDatabaseContext);

    @Test
    void createsCompanyAndMakesAuthenticatedUserCompanyAdmin() {
        UUID userId = UUID.randomUUID();
        UUID companyId = UUID.randomUUID();
        UserAccount user = activeUser(userId);
        when(users.findByExternalSubjectAndStatus("subject", UserStatus.ACTIVE)).thenReturn(Optional.of(user));
        when(companies.save(any(Company.class))).thenAnswer(invocation -> {
            Company company = invocation.getArgument(0);
            company.setId(companyId);
            return company;
        });
        when(memberships.save(any(CompanyMembership.class))).thenAnswer(invocation -> {
            CompanyMembership membership = invocation.getArgument(0);
            membership.setId(UUID.randomUUID());
            return membership;
        });

        var response = service.createCompany("subject", new CreateCompanyRequest(
                "Haul Co.", "Haul Co.", "TAX-123", "office@haulco.example",
                "+15551234567", "https://haulco.example", "10 Freight Way", "Suite 2",
                "Oakland", "California", "94607", "US", "America/Los_Angeles"));

        assertEquals(companyId, response.companyId());
        assertEquals("Haul Co.", response.companyName());
        assertEquals(CompanyRole.COMPANY_ADMIN, response.role());
        assertEquals(MemberStatus.ACTIVE, response.membershipStatus());
        var membershipCaptor = org.mockito.ArgumentCaptor.forClass(CompanyMembership.class);
        verify(memberships).save(membershipCaptor.capture());
        assertEquals(membershipCaptor.getValue().getId(), response.membershipId());
        assertEquals(userId, membershipCaptor.getValue().getUserId());
        assertEquals(companyId, membershipCaptor.getValue().getCompanyId());
        assertEquals(CompanyRole.COMPANY_ADMIN, membershipCaptor.getValue().getRole());
        assertEquals(MemberStatus.ACTIVE, membershipCaptor.getValue().getStatus());
        var companyCaptor = org.mockito.ArgumentCaptor.forClass(Company.class);
        verify(companies).save(companyCaptor.capture());
        assertEquals("TAX-123", companyCaptor.getValue().getTaxIdentifier());
        assertEquals("office@haulco.example", companyCaptor.getValue().getEmail());
        assertEquals("+15551234567", companyCaptor.getValue().getPhone());
        assertEquals("https://haulco.example", companyCaptor.getValue().getWebsite());
        assertEquals("10 Freight Way", companyCaptor.getValue().getAddressLine1());
        assertEquals("Suite 2", companyCaptor.getValue().getAddressLine2());
        assertEquals("Oakland", companyCaptor.getValue().getCity());
        assertEquals("California", companyCaptor.getValue().getStateProvince());
        assertEquals("94607", companyCaptor.getValue().getPostalCode());
        assertEquals("US", companyCaptor.getValue().getCountryCode());
        assertEquals("America/Los_Angeles", companyCaptor.getValue().getTimeZone());
        verify(tenantDatabaseContext).activate(companyId);
    }

    @Test
    void createsPendingDriverJoinRequest() {
        UUID userId = UUID.randomUUID();
        UUID companyId = UUID.randomUUID();
        UserAccount user = activeUser(userId);
        Company company = new Company();
        company.setId(companyId);
        company.setDisplayName("Haul Co.");
        when(users.findByExternalSubjectAndStatus("subject", UserStatus.ACTIVE)).thenReturn(Optional.of(user));
        when(companies.findByIdAndStatus(companyId, CompanyStatus.ACTIVE)).thenReturn(Optional.of(company));
        when(memberships.findByCompanyIdAndUserId(companyId, userId)).thenReturn(Optional.empty());
        when(memberships.save(any(CompanyMembership.class))).thenAnswer(invocation -> {
            CompanyMembership membership = invocation.getArgument(0);
            membership.setId(UUID.randomUUID());
            return membership;
        });

        var response = service.requestToJoin("subject", new JoinCompanyRequest(companyId, CompanyRole.DRIVER));

        assertEquals(companyId, response.companyId());
        assertEquals(CompanyRole.DRIVER, response.role());
        assertEquals(MemberStatus.INVITED, response.membershipStatus());
        var membershipCaptor = org.mockito.ArgumentCaptor.forClass(CompanyMembership.class);
        verify(memberships).save(membershipCaptor.capture());
        assertEquals(membershipCaptor.getValue().getId(), response.membershipId());
        assertEquals(userId, membershipCaptor.getValue().getUserId());
        assertEquals(MemberStatus.INVITED, membershipCaptor.getValue().getStatus());
    }

    @Test
    void doesNotAllowJoinRequestToGrantCompanyAdmin() {
        assertThrows(InvalidMembershipStateException.class, () -> service.requestToJoin(
                "subject", new JoinCompanyRequest(UUID.randomUUID(), CompanyRole.COMPANY_ADMIN)));

        verify(users, never()).findByExternalSubjectAndStatus(any(), any());
        verify(memberships, never()).save(any(CompanyMembership.class));
    }

    private UserAccount activeUser(UUID userId) {
        UserAccount user = new UserAccount();
        user.setId(userId);
        user.setStatus(UserStatus.ACTIVE);
        return user;
    }
}
