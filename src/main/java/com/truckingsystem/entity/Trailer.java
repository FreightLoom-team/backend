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
@Table(name = "trailers", uniqueConstraints = {
        @UniqueConstraint(name = "trailers_company_number_unique", columnNames = {"company_id", "trailer_number"})
})
public class Trailer extends AuditedEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "trailer_id")
    private UUID id;

    @NotNull
    @Column(name = "company_id", nullable = false, updatable = false)
    private UUID companyId;

    @NotNull
    @Size(max = 40)
    @Column(name = "trailer_number", nullable = false, length = 40)
    private String trailerNumber;

    @Size(min = 17, max = 17)
    @Column(length = 17)
    private String vin;

    @Size(max = 40)
    @Column(name = "trailer_type", length = 40)
    private String trailerType;

    @Size(max = 20)
    @Column(name = "license_plate", length = 20)
    private String licensePlate;

    @Size(max = 50)
    @Column(name = "plate_state", length = 50)
    private String plateState;

    @DecimalMin("0.00")
    @Digits(integer = 10, fraction = 2)
    @Column(name = "capacity_lbs", precision = 12, scale = 2)
    private BigDecimal capacityLbs;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "trailer_status", nullable = false, length = 24)
    private TrailerStatus status = TrailerStatus.AVAILABLE;
}
