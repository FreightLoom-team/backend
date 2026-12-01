package com.truckingsystem.service;

import com.truckingsystem.common.InvalidMembershipStateException;
import com.truckingsystem.common.ResourceNotFoundException;
import com.truckingsystem.entity.Company;
import com.truckingsystem.entity.CompanyMembership;
import com.truckingsystem.entity.CompanyRole;
import com.truckingsystem.entity.CompanyStatus;
import com.truckingsystem.entity.MemberStatus;
import com.truckingsystem.entity.UserAccount;
import com.truckingsystem.entity.UserStatus;
import com.truckingsystem.pojo.CompanyOnboardingResponse;
import com.truckingsystem.pojo.CreateCompanyRequest;
import com.truckingsystem.pojo.JoinCompanyRequest;
import com.truckingsystem.repository.CompanyMembershipRepository;
import com.truckingsystem.repository.CompanyRepository;
import com.truckingsystem.repository.UserAccountRepository;
import com.truckingsystem.security.TenantDatabaseContext;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;

import java.text.Normalizer;
import java.time.Instant;
import java.util.Locale;
import java.util.UUID;

@Service
@Validated
public class CompanyOnboardingService {
    private final UserAccountRepository userAccountRepository;
    private final CompanyRepository companyRepository;
    private final CompanyMembershipRepository membershipRepository;
    private final TenantDatabaseContext tenantDatabaseContext;

    public CompanyOnboardingService(
            UserAccountRepository userAccountRepository,
            CompanyRepository companyRepository,
            CompanyMembershipRepository membershipRepository,
            TenantDatabaseContext tenantDatabaseContext) {
        this.userAccountRepository = userAccountRepository;
        this.companyRepository = companyRepository;
        this.membershipRepository = membershipRepository;
        this.tenantDatabaseContext = tenantDatabaseContext;
    }

    @Transactional
    public CompanyOnboardingResponse createCompany(String externalSubject, CreateCompanyRequest request) {
        UserAccount user = findActiveUser(externalSubject);
        Company company = new Company();
        company.setLegalName(request.legalName().trim());
        company.setDisplayName(request.displayName().trim());
        company.setCompanyCode(createCompanyCode(request.legalName()));
        company.setTaxIdentifier(request.taxIdentifier());
        company.setEmail(request.email());
        company.setPhone(request.phone());
        company.setWebsite(request.website());
        company.setAddressLine1(request.addressLine1());
        company.setAddressLine2(request.addressLine2());
        company.setCity(request.city());
        company.setStateProvince(request.stateProvince());
        company.setPostalCode(request.postalCode());
        company.setCountryCode(request.countryCode().trim().toUpperCase(Locale.ROOT));
        company.setTimeZone(request.timeZone().trim());
        company.setStatus(CompanyStatus.ACTIVE);
        company = companyRepository.save(company);

        tenantDatabaseContext.activate(company.getId());
        CompanyMembership membership =
                saveMembership(user, company.getId(), CompanyRole.COMPANY_ADMIN, MemberStatus.ACTIVE);
        return new CompanyOnboardingResponse(
                membership.getId(), company.getId(), company.getDisplayName(),
                CompanyRole.COMPANY_ADMIN, MemberStatus.ACTIVE);
    }

    @Transactional
    public CompanyOnboardingResponse requestToJoin(String externalSubject, JoinCompanyRequest request) {
        if (request.requestedRole() != CompanyRole.DRIVER
                && request.requestedRole() != CompanyRole.DISPATCHER) {
            throw new InvalidMembershipStateException("Only DRIVER or DISPATCHER roles can request to join");
        }
        UserAccount user = findActiveUser(externalSubject);
        Company company = companyRepository.findByIdAndStatus(request.companyId(), CompanyStatus.ACTIVE)
                .orElseThrow(() -> new ResourceNotFoundException("Company not found"));
        tenantDatabaseContext.activate(company.getId());
        if (membershipRepository.findByCompanyIdAndUserId(company.getId(), user.getId()).isPresent()) {
            throw new InvalidMembershipStateException("A membership or join request already exists for this company");
        }
        CompanyMembership membership =
                saveMembership(user, company.getId(), request.requestedRole(), MemberStatus.INVITED);
        return new CompanyOnboardingResponse(
                membership.getId(), company.getId(), company.getDisplayName(),
                request.requestedRole(), MemberStatus.INVITED);
    }

    private UserAccount findActiveUser(String externalSubject) {
        return userAccountRepository.findByExternalSubjectAndStatus(externalSubject, UserStatus.ACTIVE)
                .orElseThrow(() -> new AccessDeniedException("The signed-in user is not registered in this service"));
    }

    private CompanyMembership saveMembership(
            UserAccount user, UUID companyId, CompanyRole role, MemberStatus status) {
        CompanyMembership membership = new CompanyMembership();
        membership.setCompanyId(companyId);
        membership.setUserId(user.getId());
        membership.setRole(role);
        membership.setStatus(status);
        membership.setJoinedAt(status == MemberStatus.ACTIVE ? Instant.now() : null);
        membership.setCreatedAt(Instant.now());
        return membershipRepository.save(membership);
    }

    private String createCompanyCode(String name) {
        String normalized = Normalizer.normalize(name, Normalizer.Form.NFKD)
                .replaceAll("\\p{M}", "")
                .toUpperCase(Locale.ROOT)
                .replaceAll("[^A-Z0-9]+", "-")
                .replaceAll("^-|-$", "");
        if (normalized.isBlank()) {
            normalized = "CARRIER";
        }
        String prefix = normalized.substring(0, Math.min(31, normalized.length())).replaceAll("-+$", "");
        return prefix + "-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT);
    }
}
