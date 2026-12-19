package com.truckingsystem.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.validation.constraints.Size;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "company_onboarding_applications")
public class CompanyOnboardingApplication extends AuditedEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "application_id")
    private UUID id;

    @Column(name = "company_id", nullable = false, updatable = false)
    private UUID companyId;

    @Column(name = "applicant_user_id", nullable = false, updatable = false)
    private UUID applicantUserId;

    @Enumerated(EnumType.STRING)
    @Column(name = "application_type", nullable = false, length = 20, updatable = false)
    private CompanyApplicationType applicationType;

    @Enumerated(EnumType.STRING)
    @Column(name = "application_status", nullable = false, length = 20)
    private CompanyApplicationStatus status = CompanyApplicationStatus.PENDING;

    @Size(max = 30)
    @Column(name = "dispatcher_phone", length = 30)
    private String dispatcherPhone;

    @Size(max = 40)
    @Column(name = "driver_code", length = 40)
    private String driverCode;

    @Size(max = 80)
    @Column(name = "driver_first_name", length = 80)
    private String driverFirstName;

    @Size(max = 80)
    @Column(name = "driver_last_name", length = 80)
    private String driverLastName;

    @Size(max = 30)
    @Column(name = "driver_phone", length = 30)
    private String driverPhone;

    @Size(max = 254)
    @Column(name = "driver_email", length = 254)
    private String driverEmail;

    @Size(max = 60)
    @Column(name = "license_number", length = 60)
    private String licenseNumber;

    @Size(max = 50)
    @Column(name = "license_state", length = 50)
    private String licenseState;

    @Size(max = 2)
    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "license_country", length = 2)
    private String licenseCountry;

    @Column(name = "license_expiry_date")
    private LocalDate licenseExpiryDate;

    @Column(name = "date_of_birth")
    private LocalDate dateOfBirth;

    @Size(max = 160)
    @Column(name = "emergency_contact", length = 160)
    private String emergencyContact;

    @Size(max = 30)
    @Column(name = "emergency_phone", length = 30)
    private String emergencyPhone;

    @Size(max = 40)
    @Column(name = "truck_number", length = 40)
    private String truckNumber;

    @Size(max = 17)
    @Column(name = "truck_vin", length = 17)
    private String truckVin;

    @Size(max = 80)
    @Column(name = "truck_make", length = 80)
    private String truckMake;

    @Size(max = 80)
    @Column(name = "truck_model", length = 80)
    private String truckModel;

    @Column(name = "truck_model_year")
    private Short truckModelYear;

    @Size(max = 20)
    @Column(name = "truck_license_plate", length = 20)
    private String truckLicensePlate;

    @Size(max = 50)
    @Column(name = "truck_plate_state", length = 50)
    private String truckPlateState;

    @Size(max = 40)
    @Column(name = "truck_type", length = 40)
    private String truckType;

    @Column(name = "truck_capacity_lbs", precision = 12, scale = 2)
    private BigDecimal truckCapacityLbs;

    @Column(name = "reviewed_by_user_id")
    private UUID reviewedByUserId;

    @Column(name = "reviewed_at")
    private Instant reviewedAt;
}
