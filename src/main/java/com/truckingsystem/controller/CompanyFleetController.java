package com.truckingsystem.controller;

import com.truckingsystem.pojo.CompanyFleetResponse;
import com.truckingsystem.pojo.CompanyInformationResponse;
import com.truckingsystem.pojo.CompanyOnboardingResponse;
import com.truckingsystem.pojo.CompanySearchResponse;
import com.truckingsystem.pojo.CreateCompanyRequest;
import com.truckingsystem.service.CompanyFleetService;
import com.truckingsystem.service.CompanyOnboardingService;
import jakarta.validation.Valid;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/companies")
@Tag(name = "Companies", description = "Company onboarding and fleet overview")
public class CompanyFleetController {
    private final CompanyFleetService companyFleetService;
    private final CompanyOnboardingService companyOnboardingService;

    public CompanyFleetController(
            CompanyFleetService companyFleetService, CompanyOnboardingService companyOnboardingService) {
        this.companyFleetService = companyFleetService;
        this.companyOnboardingService = companyOnboardingService;
    }

    @PostMapping
    @Operation(summary = "Create a company", description = "Creates a company and makes the authenticated user its company administrator.")
    public ResponseEntity<CompanyOnboardingResponse> createCompany(
            @AuthenticationPrincipal Jwt jwt, @Valid @RequestBody CreateCompanyRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(companyOnboardingService.createCompany(jwt.getSubject(), request));
    }

    @GetMapping("/fleet")
    @Operation(summary = "Get company fleet", description = "Returns a company profile with its drivers, trucks, and trailers.")
    public CompanyFleetResponse getFleet(
            @Parameter(description = "Company name within the selected tenant", required = true)
            @RequestParam String companyName) {
        return companyFleetService.getFleetByCompanyName(companyName);
    }

    @GetMapping("/information")
    @Operation(
            summary = "Get company information by name and state",
            description = "Returns the selected company's profile, active drivers and dispatchers, and trucks.")
    public CompanyInformationResponse getCompanyInformation(
            @RequestParam String companyName,
            @RequestParam String stateProvince) {
        return companyFleetService.getCompanyInformation(companyName, stateProvince);
    }

    @GetMapping("/search")
    @Operation(summary = "Find a company", description = "Matches an active company by exact name and state for join requests.")
    public java.util.List<CompanySearchResponse> search(
            @RequestParam String companyName, @RequestParam String stateProvince) {
        return companyOnboardingService.searchActiveCompanies(companyName, stateProvince);
    }
}
