package com.truckingsystem.pojo;

import jakarta.validation.constraints.Size;

public record PickupConfirmationRequest(@Size(max = 1000) String note) {
}
