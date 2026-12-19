package com.truckingsystem.pojo;

import com.truckingsystem.entity.CompanyApplicationType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CompanyMemberCreateRequest(
        @NotNull CompanyApplicationType memberType,
        @Email @NotBlank @Size(max = 254) String email,
        @NotBlank @Size(max = 80) String firstName,
        @NotBlank @Size(max = 80) String lastName,
        @Size(max = 30) String phone,
        @Valid DriverRequest driver,
        @Valid TruckRequest truck) {
}
