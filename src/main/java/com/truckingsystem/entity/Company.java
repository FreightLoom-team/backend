package com.truckingsystem.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "companies")
public class Company extends AuditedEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "company_id")
    private UUID id;

    @NotBlank
    @Size(max = 200)
    @Column(name = "legal_name", nullable = false, length = 200)
    private String legalName;

    @NotBlank
    @Size(max = 160)
    @Column(name = "display_name", nullable = false, length = 160)
    private String displayName;

    @Size(max = 40)
    @Column(name = "tax_identifier", length = 40)
    private String taxIdentifier;

    @Size(max = 254)
    @Column(length = 254)
    private String email;

    @Size(max = 30)
    @Column(length = 30)
    private String phone;

    @Size(max = 255)
    @Column(length = 255)
    private String website;

    @Size(max = 160)
    @Column(name = "address_line1", length = 160)
    private String addressLine1;

    @Size(max = 160)
    @Column(name = "address_line2", length = 160)
    private String addressLine2;

    @Size(max = 100)
    @Column(length = 100)
    private String city;

    @Size(max = 100)
    @Column(name = "state_province", length = 100)
    private String stateProvince;

    @Size(max = 20)
    @Column(name = "postal_code", length = 20)
    private String postalCode;

    @Size(min = 2, max = 2)
    @Column(name = "country_code", nullable = false, length = 2)
    private String countryCode = "US";

    @Size(max = 64)
    @Column(name = "time_zone", nullable = false, length = 64)
    private String timeZone = "UTC";

    @Enumerated(EnumType.STRING)
    @Column(name = "company_status", nullable = false, length = 20)
    private CompanyStatus status = CompanyStatus.ACTIVE;

    @NotBlank
    @Size(max = 40)
    @Column(name = "company_code", nullable = false, unique = true, length = 40)
    private String companyCode;
}
