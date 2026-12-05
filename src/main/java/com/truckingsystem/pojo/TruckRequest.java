package com.truckingsystem.pojo;

import com.truckingsystem.entity.TruckStatus;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record TruckRequest(
        @NotBlank @Size(max = 40) String truckNumber,
        @Size(min = 17, max = 17) String vin,
        @Size(max = 80) String make,
        @Size(max = 80) String model,
        @Min(1900) @Max(2200) Short modelYear,
        @Size(max = 20) String licensePlate,
        @Size(max = 50) String plateState,
        @Size(max = 40) String truckType,
        @DecimalMin("0.00") @Digits(integer = 10, fraction = 2) BigDecimal capacityLbs,
        TruckStatus status) {
}
