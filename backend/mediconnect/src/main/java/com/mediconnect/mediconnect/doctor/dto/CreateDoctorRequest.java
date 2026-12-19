package com.mediconnect.mediconnect.doctor.dto;

import java.math.BigDecimal;

import com.mediconnect.mediconnect.doctor.Specialty;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record CreateDoctorRequest(
    @NotNull Specialty specialty,
    @NotBlank String city,
    @NotNull @Positive BigDecimal consultationFee,
    @NotNull @Min(0) Integer experienceYears

) {

}
