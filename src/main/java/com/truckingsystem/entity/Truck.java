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
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "trucks", uniqueConstraints = {
        @UniqueConstraint(name = "trucks_company_number_unique", columnNames = {"company_id", "truck_number"})
})
public class Truck extends AuditedEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "truck_id")
    private UUID id;

    @NotNull
    @Column(name = "company_id", nullable = false, updatable = false)
    private UUID companyId;

    @Column(name = "owner_driver_id")
    private UUID ownerDriverId;

    @NotBlank
    @Size(max = 40)
    @Column(name = "truck_number", nullable = false, length = 40)
    private String truckNumber;

    @Size(min = 17, max = 17)
    @Column(length = 17)
    private String vin;

    @Size(max = 80)
    @Column(length = 80)
    private String make;

    @Size(max = 80)
    @Column(length = 80)
    private String model;

    @Column(name = "model_year")
    private Short modelYear;

    @Size(max = 20)
    @Column(name = "license_plate", length = 20)
    private String licensePlate;

    @Size(max = 50)
    @Column(name = "plate_state", length = 50)
    private String plateState;

    @Size(max = 40)
    @Column(name = "truck_type", length = 40)
    private String truckType;

    @DecimalMin("0.00")
    @Digits(integer = 10, fraction = 2)
    @Column(name = "capacity_lbs", precision = 12, scale = 2)
    private BigDecimal capacityLbs;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "current_status", nullable = false, length = 24)
    private TruckStatus status = TruckStatus.AVAILABLE;
}
