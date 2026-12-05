package com.truckingsystem.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "drivers", uniqueConstraints = {
        @UniqueConstraint(name = "drivers_company_code_unique", columnNames = {"company_id", "driver_code"})
})
public class Driver extends AuditedEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "driver_id")
    private UUID id;

    @NotNull
    @Column(name = "company_id", nullable = false, updatable = false)
    private UUID companyId;

    @Column(name = "user_id")
    private UUID userId;

    @Size(max = 40)
    @NotBlank
    @Column(name = "driver_code", nullable = false, length = 40)
    private String driverCode;

    @Size(max = 80)
    @NotBlank
    @Column(name = "first_name", nullable = false, length = 80)
    private String firstName;

    @Size(max = 80)
    @NotBlank
    @Column(name = "last_name", nullable = false, length = 80)
    private String lastName;

    @Size(max = 30)
    @Column(length = 30)
    private String phone;

    @Size(max = 254)
    @Column(length = 254)
    private String email;

    @Size(max = 60)
    @Column(name = "license_number", length = 60)
    private String licenseNumber;

    @Size(max = 50)
    @Column(name = "license_state", length = 50)
    private String licenseState;

    @Size(max = 2)
    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "license_country", length = 2)
    private String licenseCountry = "US";

    @Column(name = "license_expiry_date")
    private LocalDate licenseExpiryDate;

    @Column(name = "date_of_birth")
    private LocalDate dateOfBirth;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "employment_type", nullable = false, length = 20)
    private EmploymentType employmentType = EmploymentType.COMPANY;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "driver_status", nullable = false, length = 20)
    private DriverStatus status = DriverStatus.ACTIVE;

    @Size(max = 160)
    @Column(name = "emergency_contact", length = 160)
    private String emergencyContact;

    @Size(max = 30)
    @Column(name = "emergency_phone", length = 30)
    private String emergencyPhone;
}
