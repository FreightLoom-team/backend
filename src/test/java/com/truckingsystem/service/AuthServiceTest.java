package com.truckingsystem.service;

import com.truckingsystem.common.EmailAlreadyRegisteredException;
import com.truckingsystem.common.InvalidCredentialsException;
import com.truckingsystem.entity.Company;
import com.truckingsystem.entity.CompanyMembership;
import com.truckingsystem.entity.CompanyRole;
import com.truckingsystem.entity.CompanyStatus;
import com.truckingsystem.entity.MemberStatus;
import com.truckingsystem.entity.UserAccount;
import com.truckingsystem.entity.UserStatus;
import com.truckingsystem.pojo.SignInRequest;
import com.truckingsystem.pojo.SignUpRequest;
import com.truckingsystem.repository.CompanyMembershipRepository;
import com.truckingsystem.repository.CompanyRepository;
import com.truckingsystem.repository.UserAccountRepository;
import com.truckingsystem.service.SupabaseAuthClient.SupabaseUser;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AuthServiceTest {
    private final UserAccountRepository users = mock(UserAccountRepository.class);
    private final CompanyMembershipRepository memberships = mock(CompanyMembershipRepository.class);
    private final CompanyRepository companies = mock(CompanyRepository.class);
    private final SupabaseAuthClient supabaseAuthClient = mock(SupabaseAuthClient.class);
    private final AuthService service = new AuthService(users, supabaseAuthClient, memberships, companies);

    @Test
    void signupCreatesOnlyAnAccountWithoutCompanyMembership() {
        UUID userId = UUID.randomUUID();
        when(supabaseAuthClient.signUp(any())).thenReturn(
                new SupabaseUser("supabase-user", "driver@example.com", null));
        when(users.findByExternalSubject("supabase-user")).thenReturn(Optional.empty());
        when(users.findByEmailIgnoreCase("driver@example.com")).thenReturn(Optional.empty());
        when(users.existsByEmailIgnoreCase("driver@example.com")).thenReturn(false);
        when(users.saveAndFlush(any(UserAccount.class))).thenAnswer(invocation -> {
            UserAccount user = invocation.getArgument(0);
            user.setId(userId);
            return user;
        });

        var response = service.signUp(
                new SignUpRequest("driver@example.com", "strong-password", "Casey", "Driver"));

        assertEquals(userId, response.userId());
        assertEquals("Casey", response.firstName());
        assertEquals("Driver", response.lastName());
        assertEquals("driver@example.com", response.email());
        assertNull(response.companyId());
        assertNull(response.role());
        assertNull(response.membershipStatus());
        assertEquals(UserStatus.INVITED, response.accountStatus());
        var userCaptor = org.mockito.ArgumentCaptor.forClass(UserAccount.class);
        verify(users).saveAndFlush(userCaptor.capture());
        assertEquals("supabase-user", userCaptor.getValue().getExternalSubject());
        assertEquals(UserStatus.INVITED, userCaptor.getValue().getStatus());
    }

    @Test
    void signInActivatesConfirmedInvitedAccountAndReturnsSupabaseTokens() {
        UUID userId = UUID.randomUUID();
        UserAccount user = new UserAccount();
        user.setId(userId);
        user.setExternalSubject("supabase-user");
        user.setEmail("driver@example.com");
        user.setFirstName("Casey");
        user.setLastName("Driver");
        user.setStatus(UserStatus.INVITED);
        when(supabaseAuthClient.signIn(any())).thenReturn(new SupabaseUser(
                "supabase-user", "driver@example.com", "access", "refresh", 3600L, "bearer", true));
        when(users.findByExternalSubject("supabase-user")).thenReturn(Optional.of(user));
        when(users.saveAndFlush(user)).thenReturn(user);

        var response = service.signIn(new SignInRequest("driver@example.com", "secret"));

        assertEquals(userId, response.userId());
        assertEquals(UserStatus.ACTIVE, response.accountStatus());
        assertEquals("access", response.accessToken());
        assertEquals("refresh", response.refreshToken());
        assertEquals(3600L, response.expiresIn());
        verify(users).saveAndFlush(user);
    }

    @Test
    void signInReturnsActiveCompanyMemberships() {
        UUID userId = UUID.randomUUID();
        UUID companyId = UUID.randomUUID();
        UserAccount user = new UserAccount();
        user.setId(userId);
        user.setExternalSubject("supabase-user");
        user.setEmail("driver@example.com");
        user.setFirstName("Casey");
        user.setLastName("Driver");
        user.setStatus(UserStatus.ACTIVE);

        CompanyMembership membership = new CompanyMembership();
        membership.setCompanyId(companyId);
        membership.setUserId(userId);
        membership.setRole(CompanyRole.DRIVER);
        membership.setStatus(MemberStatus.ACTIVE);

        Company company = new Company();
        company.setId(companyId);
        company.setDisplayName("Haul Co.");
        company.setStatus(CompanyStatus.ACTIVE);

        when(supabaseAuthClient.signIn(any())).thenReturn(new SupabaseUser(
                "supabase-user", "driver@example.com", "access", "refresh", 3600L, "bearer", true));
        when(users.findByExternalSubject("supabase-user")).thenReturn(Optional.of(user));
        when(memberships.findAllByUserIdAndStatusOrderByCreatedAtAsc(userId, MemberStatus.ACTIVE))
                .thenReturn(List.of(membership));
        when(companies.findByIdAndStatus(companyId, CompanyStatus.ACTIVE)).thenReturn(Optional.of(company));

        var response = service.signIn(new SignInRequest("driver@example.com", "secret"));

        assertEquals(1, response.memberships().size());
        assertEquals(companyId, response.memberships().get(0).companyId());
        assertEquals("Haul Co.", response.memberships().get(0).companyName());
        assertEquals(CompanyRole.DRIVER, response.memberships().get(0).role());
    }

    @Test
    void signInRejectsIdentityWithoutLocalAccount() {
        when(supabaseAuthClient.signIn(any())).thenReturn(new SupabaseUser(
                "supabase-user", "driver@example.com", "access", "refresh", 3600L, "bearer", true));
        when(users.findByExternalSubject("supabase-user")).thenReturn(Optional.empty());
        when(users.findByEmailIgnoreCase("driver@example.com")).thenReturn(Optional.empty());

        assertThrows(InvalidCredentialsException.class,
                () -> service.signIn(new SignInRequest("driver@example.com", "secret")));
    }

}
