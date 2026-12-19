package com.mediconnect.mediconnect.doctor.dto;

import java.math.BigDecimal;

import com.mediconnect.mediconnect.doctor.Doctor;
import com.mediconnect.mediconnect.doctor.Specialty;

public record DoctorResponse(
        Long id,
        String fullName,
        Specialty specialty,
        String city,
        BigDecimal consultationFee,
        Integer experienceYears
) {
    public static DoctorResponse from(Doctor doctor){
        return new DoctorResponse(
            doctor.getId(), 
            doctor.getUser().getFullName(),
            doctor.getSpecialty(),
            doctor.getCity(),
            doctor.getConsultationFee(),
            doctor.getExperienceYears()
        
        );
    }

}
