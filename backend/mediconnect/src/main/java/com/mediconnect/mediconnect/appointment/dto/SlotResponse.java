package com.mediconnect.mediconnect.appointment.dto;

import java.time.Instant;

import com.mediconnect.mediconnect.appointment.SlotStatus;
import com.mediconnect.mediconnect.appointment.TimeSlot;

public record SlotResponse(
    Long id,
    Instant startTime,
    Instant endTime,
    SlotStatus status
    
) { public static SlotResponse from(TimeSlot slot){
    return new SlotResponse(slot.getId(), 
    slot.getStartTime(), slot.getEndTime(), slot.getStatus());
}

}
