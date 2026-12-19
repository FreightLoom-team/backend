package com.truckingsystem.controller;

import com.truckingsystem.pojo.CompanyOnboardingResponse;
import com.truckingsystem.pojo.AcceptCompanyInvitationRequest;
import com.truckingsystem.pojo.JoinCompanyRequest;
import com.truckingsystem.pojo.PendingMembershipResponse;
import com.truckingsystem.service.CompanyMembershipService;
import com.truckingsystem.service.CompanyOnboardingService;
import jakarta.validation.Valid;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/company-memberships")
@Tag(name = "Company memberships", description = "Request, review, and approve company membership")
public class CompanyMembershipController {
    private final CompanyMembershipService membershipService;
    private final CompanyOnboardingService companyOnboardingService;

    public CompanyMembershipController(
            CompanyMembershipService membershipService, CompanyOnboardingService companyOnboardingService) {
        this.membershipService = membershipService;
        this.companyOnboardingService = companyOnboardingService;
    }

    @PostMapping("/join")
    @Operation(summary = "Legacy join request", description = "Deprecated. Use the company onboarding applications endpoint so an administrator can review profile details.")
    public ResponseEntity<CompanyOnboardingResponse> requestToJoin(
            @AuthenticationPrincipal Jwt jwt, @Valid @RequestBody JoinCompanyRequest request) {
        return ResponseEntity.status(HttpStatus.ACCEPTED)
                .body(companyOnboardingService.requestToJoin(jwt.getSubject(), request));
    }

    @GetMapping("/pending")
    @Operation(summary = "List pending join requests", description = "Company administrators and fleet managers can review requests.")
    public List<PendingMembershipResponse> listPending() {
        return membershipService.listPendingMemberships();
    }

    @PatchMapping("/{membershipId}/activate")
    @Operation(summary = "Approve a join request", description = "Activates an invited membership in the selected company.")
    public ResponseEntity<Void> activate(@PathVariable UUID membershipId) {
        membershipService.activateInvitation(membershipId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/accept")
    @Operation(summary = "Accept a company invitation", description = "Activates the signed-in user's pending company invitation after email confirmation.")
    public ResponseEntity<Void> acceptInvitation(
            @AuthenticationPrincipal Jwt jwt, @Valid @RequestBody AcceptCompanyInvitationRequest request) {
        membershipService.acceptInvitation(jwt.getSubject(), request.companyId());
        return ResponseEntity.noContent().build();
    }
}
