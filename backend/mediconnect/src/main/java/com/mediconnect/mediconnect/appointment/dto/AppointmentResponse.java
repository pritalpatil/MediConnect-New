package com.mediconnect.mediconnect.appointment.dto;

import java.time.Instant;

import com.mediconnect.mediconnect.appointment.Appointment;
import com.mediconnect.mediconnect.doctor.Specialty;

public record AppointmentResponse(
        Long id,
        Appointment.Status status,
        Long slotId,
        Instant startTime,
        Instant endTime,
        String doctorName,
        Specialty specialty,
        String city


) { public static AppointmentResponse from(Appointment appointment){
    var slot = appointment.getSlot();
    var doctor = slot.getDoctor();
    return new AppointmentResponse(
                appointment.getId(),
                appointment.getStatus(),
                slot.getId(),
                slot.getStartTime(),
                slot.getEndTime(),
                doctor.getUser().getFullName(),
                doctor.getSpecialty(),
                doctor.getCity()
            
            );
}

}
