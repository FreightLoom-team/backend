package com.truckingsystem.repository;

import com.truckingsystem.entity.MemberStatus;
import com.truckingsystem.entity.CompanyMembership;
import com.truckingsystem.entity.CompanyRole;
import org.springframework.data.repository.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CompanyMembershipRepository extends Repository<CompanyMembership, UUID> {
    CompanyMembership save(CompanyMembership member);

    boolean existsByCompanyIdAndUserIdAndStatus(
            UUID companyId, UUID userId, MemberStatus status);

    boolean existsByCompanyIdAndUserIdAndRoleInAndStatus(
            UUID companyId, UUID userId, Collection<CompanyRole> roles, MemberStatus status);

    Optional<CompanyMembership> findByCompanyIdAndUserId(UUID companyId, UUID userId);

    List<CompanyMembership> findAllByCompanyIdAndStatusOrderByCreatedAtAsc(
            UUID companyId, MemberStatus status);

    List<CompanyMembership> findAllByUserIdAndStatusOrderByCreatedAtAsc(
            UUID userId, MemberStatus status);

    List<CompanyMembership> findAllByCompanyIdAndRoleAndStatus(
            UUID companyId, CompanyRole role, MemberStatus status);

    Optional<CompanyMembership> findByIdAndCompanyId(UUID id, UUID companyId);

}
