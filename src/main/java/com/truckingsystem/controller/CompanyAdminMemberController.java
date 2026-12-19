package com.truckingsystem.controller;

import com.truckingsystem.pojo.CompanyMemberCreateRequest;
import com.truckingsystem.pojo.CompanyMemberCreateResponse;
import com.truckingsystem.service.CompanyAdminMemberService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/company-admin/members")
@Tag(name = "Company administration", description = "Create company drivers, contractors, and dispatchers")
public class CompanyAdminMemberController {
    private final CompanyAdminMemberService memberService;

    public CompanyAdminMemberController(CompanyAdminMemberService memberService) {
        this.memberService = memberService;
    }

    @PostMapping
    @Operation(summary = "Create or invite a company member", description = "Adds an existing account immediately or emails a Supabase invitation to a new account.")
    public ResponseEntity<CompanyMemberCreateResponse> create(
            @Valid @RequestBody CompanyMemberCreateRequest request) {
        CompanyMemberCreateResponse response = memberService.create(request);
        return ResponseEntity.status(response.invitationSent() ? HttpStatus.ACCEPTED : HttpStatus.CREATED)
                .body(response);
    }
}
