package com.mediconnect.mediconnect.appointment.dto;

import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.time.Instant;

public record CreateSlotRequest(
        @NotNull @Future Instant startTime,
        @NotNull @Min(10) @Max(120) Integer durationMinutes
) {}