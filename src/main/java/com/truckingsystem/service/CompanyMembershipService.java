package com.truckingsystem.service;

import com.truckingsystem.common.InvalidMembershipStateException;
import com.truckingsystem.common.ResourceNotFoundException;
import com.truckingsystem.common.TenantContext;
import com.truckingsystem.entity.CompanyMembership;
import com.truckingsystem.entity.MemberStatus;
import com.truckingsystem.entity.CompanyRole;
import com.truckingsystem.entity.UserAccount;
import com.truckingsystem.pojo.PendingMembershipResponse;
import com.truckingsystem.repository.CompanyRepository;
import com.truckingsystem.repository.CompanyMembershipRepository;
import com.truckingsystem.repository.DriverRepository;
import com.truckingsystem.repository.TruckRepository;
import com.truckingsystem.repository.UserAccountRepository;
import com.truckingsystem.security.TenantDatabaseContext;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class CompanyMembershipService {
    private static final List<CompanyRole> MEMBERSHIP_ADMIN_ROLES =
            List.of(CompanyRole.COMPANY_ADMIN, CompanyRole.FLEET_MANAGER);

    private final CompanyMembershipRepository memberRepository;
    private final UserAccountRepository userAccountRepository;
    private final TenantDatabaseContext tenantDatabaseContext;
    private final CompanyRepository companyRepository;
    private final DriverRepository driverRepository;
    private final TruckRepository truckRepository;

    public CompanyMembershipService(
            CompanyMembershipRepository memberRepository,
            UserAccountRepository userAccountRepository,
            TenantDatabaseContext tenantDatabaseContext,
            CompanyRepository companyRepository,
            DriverRepository driverRepository,
            TruckRepository truckRepository) {
        this.memberRepository = memberRepository;
        this.userAccountRepository = userAccountRepository;
        this.tenantDatabaseContext = tenantDatabaseContext;
        this.companyRepository = companyRepository;
        this.driverRepository = driverRepository;
        this.truckRepository = truckRepository;
    }

    @Transactional
    public void acceptInvitation(String externalSubject, UUID companyId) {
        UserAccount user = userAccountRepository
                .findByExternalSubjectAndStatus(externalSubject, com.truckingsystem.entity.UserStatus.ACTIVE)
                .orElseThrow(() -> new AccessDeniedException("An active account is required to accept an invitation"));
        if (companyRepository.findByIdAndStatus(companyId, com.truckingsystem.entity.CompanyStatus.ACTIVE).isEmpty()) {
            throw new ResourceNotFoundException("Company not found");
        }
        tenantDatabaseContext.activate(companyId);
        CompanyMembership membership = memberRepository.findByCompanyIdAndUserId(companyId, user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Company invitation not found"));
        if (membership.getStatus() != MemberStatus.INVITED) {
            throw new InvalidMembershipStateException("Only invited memberships can be accepted");
        }
        membership.setStatus(MemberStatus.ACTIVE);
        membership.setJoinedAt(java.time.Instant.now());
        memberRepository.save(membership);
        if (membership.getRole() == CompanyRole.DRIVER) {
            activateDriverAssets(companyId, user.getId());
        }
    }

    @Transactional
    public void activateInvitation(UUID membershipId) {
        TenantContext.Scope scope = TenantContext.current()
                .orElseThrow(() -> new IllegalStateException("Tenant scope is not established"));
        tenantDatabaseContext.activate(scope.companyId());
        requireMembershipManager(scope);

        CompanyMembership member = memberRepository
                .findByIdAndCompanyId(membershipId, scope.companyId())
                .orElseThrow(() -> new ResourceNotFoundException("Membership not found"));
        if (member.getStatus() != MemberStatus.INVITED) {
            throw new InvalidMembershipStateException("Only invited memberships can be activated");
        }

        member.setStatus(MemberStatus.ACTIVE);
        member.setJoinedAt(java.time.Instant.now());
        memberRepository.save(member);
        if (member.getRole() == CompanyRole.DRIVER) {
            activateDriverAssets(member.getCompanyId(), member.getUserId());
        }
    }

    @Transactional(readOnly = true)
    public List<PendingMembershipResponse> listPendingMemberships() {
        TenantContext.Scope scope = TenantContext.current()
                .orElseThrow(() -> new IllegalStateException("Tenant scope is not established"));
        tenantDatabaseContext.activate(scope.companyId());
        requireMembershipManager(scope);
        List<CompanyMembership> pendingMemberships = memberRepository.findAllByCompanyIdAndStatusOrderByCreatedAtAsc(
                scope.companyId(), MemberStatus.INVITED);
        var usersById = userAccountRepository.findAllById(
                        pendingMemberships.stream().map(CompanyMembership::getUserId).toList())
                .stream()
                .collect(java.util.stream.Collectors.toMap(UserAccount::getId, user -> user));
        return pendingMemberships.stream()
                .map(membership -> {
                    UserAccount user = usersById.get(membership.getUserId());
                    if (user == null) {
                        throw new IllegalStateException("Pending membership references a missing user");
                    }
                    return new PendingMembershipResponse(
                            membership.getId(), membership.getCompanyId(), user.getId(),
                            user.getFirstName(), user.getLastName(), user.getEmail(),
                            membership.getRole(), membership.getCreatedAt());
                })
                .toList();
    }

    private void requireMembershipManager(TenantContext.Scope scope) {
        boolean canManageMemberships = memberRepository
                .existsByCompanyIdAndUserIdAndRoleInAndStatus(
                        scope.companyId(), scope.userId(), MEMBERSHIP_ADMIN_ROLES, MemberStatus.ACTIVE);
        if (!canManageMemberships) {
            throw new AccessDeniedException(
                    "Only company administrators and fleet managers can manage memberships");
        }
    }

    private void activateDriverAssets(UUID companyId, UUID userId) {
        driverRepository.findByCompanyIdAndUserId(companyId, userId).ifPresent(driver -> {
            driver.setStatus(com.truckingsystem.entity.DriverStatus.ACTIVE);
            driverRepository.save(driver);
            truckRepository.findAllByCompanyIdAndOwnerDriverId(companyId, driver.getId())
                    .forEach(truck -> {
                        truck.setStatus(com.truckingsystem.entity.TruckStatus.AVAILABLE);
                        truckRepository.save(truck);
                    });
        });
    }
}
