package com.truckingsystem.pojo;

import com.truckingsystem.entity.LoadStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ChangeLoadStatusRequest(
        @NotNull LoadStatus status,
        @Size(max = 1000) String note) {
}
