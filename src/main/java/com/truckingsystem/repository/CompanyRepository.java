package com.truckingsystem.repository;

import com.truckingsystem.entity.Company;
import com.truckingsystem.entity.CompanyStatus;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.repository.Repository;

import java.util.Optional;
import java.util.UUID;

public interface CompanyRepository extends Repository<Company, UUID> {
    Company save(Company company);

    Optional<Company> findById(UUID id);

    Optional<Company> findByIdAndStatus(UUID id, CompanyStatus status);

    @Query("""
            select company from Company company
            where company.id = :companyId
              and company.status = :status
              and (lower(company.legalName) = lower(:name)
                   or lower(company.displayName) = lower(:name))
            """)
    Optional<Company> findActiveByIdAndName(
            @Param("companyId") UUID companyId,
            @Param("status") CompanyStatus status,
            @Param("name") String name);
}
