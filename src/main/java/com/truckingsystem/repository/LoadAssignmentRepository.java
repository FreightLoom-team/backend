package com.truckingsystem.repository;

import com.truckingsystem.entity.AssignmentStatus;
import com.truckingsystem.entity.LoadAssignment;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface LoadAssignmentRepository extends Repository<LoadAssignment, UUID> {
    LoadAssignment save(LoadAssignment assignment);

    boolean existsByCompanyIdAndDriverIdAndStatus(
            UUID companyId, UUID driverId, AssignmentStatus status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select assignment from LoadAssignment assignment
            where assignment.companyId = :companyId
              and assignment.loadId = :loadId
              and assignment.status = :status
            """)
    Optional<LoadAssignment> findByCompanyIdAndLoadIdAndStatusForUpdate(
            @Param("companyId") UUID companyId,
            @Param("loadId") UUID loadId,
            @Param("status") AssignmentStatus status);
}
