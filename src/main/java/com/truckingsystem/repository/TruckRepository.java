package com.truckingsystem.repository;

import com.truckingsystem.entity.Truck;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TruckRepository extends Repository<Truck, UUID> {
    Truck save(Truck truck);

    boolean existsByCompanyIdAndTruckNumber(UUID companyId, String truckNumber);

    Optional<Truck> findByIdAndCompanyId(UUID id, UUID companyId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select truck from Truck truck where truck.id = :id and truck.companyId = :companyId")
    Optional<Truck> findByIdAndCompanyIdForUpdate(
            @Param("id") UUID id, @Param("companyId") UUID companyId);

    List<Truck> findAllByCompanyIdOrderByTruckNumber(UUID companyId);

    List<Truck> findAllByCompanyIdAndOwnerDriverId(UUID companyId, UUID ownerDriverId);
}
