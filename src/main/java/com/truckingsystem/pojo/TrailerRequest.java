package com.truckingsystem.pojo;

import com.truckingsystem.entity.TrailerStatus;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record TrailerRequest(
        @NotBlank @Size(max = 40) String trailerNumber,
        @Size(min = 17, max = 17) String vin,
        @Size(max = 40) String trailerType,
        @Size(max = 20) String licensePlate,
        @Size(max = 50) String plateState,
        @DecimalMin("0.00") @Digits(integer = 10, fraction = 2) BigDecimal capacityLbs,
        TrailerStatus status) {
}
