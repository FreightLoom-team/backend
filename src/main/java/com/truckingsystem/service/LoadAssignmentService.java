package com.truckingsystem.service;

import com.truckingsystem.common.InvalidLoadTransitionException;
import com.truckingsystem.common.InvalidLoadAssignmentException;
import com.truckingsystem.common.ResourceNotFoundException;
import com.truckingsystem.common.TenantContext;
import com.truckingsystem.entity.AssignmentStatus;
import com.truckingsystem.entity.CompanyRole;
import com.truckingsystem.entity.DriverStatus;
import com.truckingsystem.entity.Load;
import com.truckingsystem.entity.LoadAssignment;
import com.truckingsystem.entity.LoadStatus;
import com.truckingsystem.entity.MemberStatus;
import com.truckingsystem.entity.TruckStatus;
import com.truckingsystem.pojo.AssignLoadRequest;
import com.truckingsystem.repository.CompanyMembershipRepository;
import com.truckingsystem.repository.DriverRepository;
import com.truckingsystem.repository.LoadAssignmentRepository;
import com.truckingsystem.repository.LoadRepository;
import com.truckingsystem.repository.TruckRepository;
import com.truckingsystem.security.TenantDatabaseContext;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
@Validated
public class LoadAssignmentService {
    private static final List<CompanyRole> LOAD_MANAGER_ROLES =
            List.of(CompanyRole.COMPANY_ADMIN, CompanyRole.FLEET_MANAGER, CompanyRole.DISPATCHER);

    private final LoadRepository loadRepository;
    private final LoadAssignmentRepository assignmentRepository;
    private final DriverRepository driverRepository;
    private final TruckRepository truckRepository;
    private final CompanyMembershipRepository membershipRepository;
    private final TenantDatabaseContext tenantDatabaseContext;
    private final LoadStatusService loadStatusService;

    public LoadAssignmentService(
            LoadRepository loadRepository,
            LoadAssignmentRepository assignmentRepository,
            DriverRepository driverRepository,
            TruckRepository truckRepository,
            CompanyMembershipRepository membershipRepository,
            TenantDatabaseContext tenantDatabaseContext,
            LoadStatusService loadStatusService) {
        this.loadRepository = loadRepository;
        this.assignmentRepository = assignmentRepository;
        this.driverRepository = driverRepository;
        this.truckRepository = truckRepository;
        this.membershipRepository = membershipRepository;
        this.tenantDatabaseContext = tenantDatabaseContext;
        this.loadStatusService = loadStatusService;
    }

    @Transactional
    public LoadAssignment assignLoad(UUID loadId, @Valid @NotNull AssignLoadRequest request) {
        TenantContext.Scope scope = authorizeLoadManagement();

        Load load = loadRepository.findByIdAndCompanyIdForUpdate(loadId, scope.companyId())
                .orElseThrow(() -> new ResourceNotFoundException("Load not found"));
        if (load.getStatus() != LoadStatus.ACCEPTED) {
            throw new InvalidLoadTransitionException(load.getStatus(), LoadStatus.ASSIGNED);
        }

        var driver = driverRepository.findByIdAndCompanyIdForUpdate(request.driverId(), scope.companyId())
                .orElseThrow(() -> new ResourceNotFoundException("Driver not found"));
        if (driver.getStatus() != DriverStatus.ACTIVE) {
            throw new InvalidLoadAssignmentException("Only active drivers can be assigned loads");
        }
        if (assignmentRepository.existsByCompanyIdAndDriverIdAndStatus(
                scope.companyId(), driver.getId(), AssignmentStatus.ACTIVE)) {
            throw new InvalidLoadAssignmentException("Driver already has an active load assignment");
        }

        var truck = truckRepository.findByIdAndCompanyIdForUpdate(request.truckId(), scope.companyId())
                .orElseThrow(() -> new ResourceNotFoundException("Truck not found"));
        if (truck.getStatus() != TruckStatus.AVAILABLE) {
            throw new InvalidLoadAssignmentException("Truck is not available for assignment");
        }

        Instant now = Instant.now();
        LoadAssignment assignment = new LoadAssignment();
        assignment.setCompanyId(scope.companyId());
        assignment.setLoadId(load.getId());
        assignment.setDriverId(driver.getId());
        assignment.setTruckId(truck.getId());
        assignment.setAssignedByUserId(scope.userId());
        assignment.setStatus(AssignmentStatus.ACTIVE);
        assignment.setAssignedAt(now);
        assignment.setNotes(request.notes());
        assignment = assignmentRepository.save(assignment);

        truck.setStatus(TruckStatus.ASSIGNED);
        truckRepository.save(truck);
        loadStatusService.changeStatus(load.getId(), LoadStatus.ASSIGNED, request.notes());
        return assignment;
    }

    private TenantContext.Scope authorizeLoadManagement() {
        TenantContext.Scope scope = TenantContext.current()
                .orElseThrow(() -> new IllegalStateException("Tenant scope is not established"));
        tenantDatabaseContext.activate(scope.companyId());
        boolean canManageLoads = membershipRepository
                .existsByCompanyIdAndUserIdAndRoleInAndStatus(
                        scope.companyId(), scope.userId(), LOAD_MANAGER_ROLES, MemberStatus.ACTIVE);
        if (!canManageLoads) {
            throw new AccessDeniedException(
                    "Only company administrators, fleet managers, and dispatchers can assign loads");
        }
        return scope;
    }
}
