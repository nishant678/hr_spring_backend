package com.hr.demo.hr.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record OfficeLocationRequest(
        @NotNull @DecimalMin("-90") @DecimalMax("90") Double officeLatitude,
        @NotNull @DecimalMin("-180") @DecimalMax("180") Double officeLongitude,
        @NotNull @Positive Integer officeRadiusMeters) {}
