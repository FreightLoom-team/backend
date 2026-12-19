package com.truckingsystem.controller;

import com.truckingsystem.pojo.CompanyApplicationRequest;
import com.truckingsystem.pojo.CompanyApplicationResponse;
import com.truckingsystem.service.CompanyApplicationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/company-onboarding/applications")
@Tag(name = "Company applications", description = "Apply to join a company and review applications")
public class CompanyApplicationController {
    private final CompanyApplicationService applicationService;

    public CompanyApplicationController(CompanyApplicationService applicationService) {
        this.applicationService = applicationService;
    }

    @PostMapping
    @Operation(summary = "Submit a company application", description = "Submits a driver, dispatcher, or owner-operator application for company review.")
    public ResponseEntity<CompanyApplicationResponse> submit(
            @AuthenticationPrincipal Jwt jwt, @Valid @RequestBody CompanyApplicationRequest request) {
        return ResponseEntity.status(HttpStatus.ACCEPTED)
                .body(applicationService.submit(jwt.getSubject(), request));
    }

    @GetMapping("/pending")
    @Operation(summary = "List pending applications", description = "Company owners can see full applicant, driver, and contractor truck details.")
    public List<CompanyApplicationResponse> listPending() {
        return applicationService.listPending();
    }

    @PatchMapping("/{applicationId}/approve")
    @Operation(summary = "Approve an application", description = "Creates the membership and driver/truck records after approval.")
    public CompanyApplicationResponse approve(@PathVariable UUID applicationId) {
        return applicationService.approve(applicationId);
    }

    @PatchMapping("/{applicationId}/reject")
    @Operation(summary = "Reject an application")
    public CompanyApplicationResponse reject(@PathVariable UUID applicationId) {
        return applicationService.reject(applicationId);
    }
}
