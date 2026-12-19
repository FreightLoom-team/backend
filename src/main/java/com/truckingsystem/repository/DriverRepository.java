package com.truckingsystem.repository;

import com.truckingsystem.entity.Driver;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DriverRepository extends Repository<Driver, UUID> {
    Driver save(Driver driver);

    boolean existsByCompanyIdAndDriverCode(UUID companyId, String driverCode);

    Optional<Driver> findByIdAndCompanyId(UUID id, UUID companyId);

    Optional<Driver> findByCompanyIdAndUserId(UUID companyId, UUID userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select driver from Driver driver where driver.id = :id and driver.companyId = :companyId")
    Optional<Driver> findByIdAndCompanyIdForUpdate(
            @Param("id") UUID id, @Param("companyId") UUID companyId);

    List<Driver> findAllByCompanyIdOrderByLastNameAscFirstNameAsc(UUID companyId);
}
