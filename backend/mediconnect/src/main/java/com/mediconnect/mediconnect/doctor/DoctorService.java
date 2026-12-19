package com.mediconnect.mediconnect.doctor;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mediconnect.mediconnect.common.exception.ConflictException;
import com.mediconnect.mediconnect.doctor.dto.CreateDoctorRequest;
import com.mediconnect.mediconnect.doctor.dto.DoctorResponse;
import com.mediconnect.mediconnect.user.UserRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class DoctorService {
    private final DoctorRepository doctorRepository;
    private final UserRepository userRepository;

    @Transactional
    public DoctorResponse createProfile(Long userId, CreateDoctorRequest request){
        if(doctorRepository.existsByUserId(userId)){
            throw new ConflictException("Doctor profile already exists");
        }

        Doctor doctor = new Doctor();
        doctor.setUser(userRepository.getReferenceById(userId));
        doctor.setSpecialty(request.specialty());
        doctor.setCity(request.city().trim());
        doctor.setConsultationFee(request.consultationFee());
        doctor.setExperienceYears(request.experienceYears());

        return DoctorResponse.from(doctorRepository.save(doctor));

    }

    @Transactional(readOnly = true)
    public Page<DoctorResponse> search(Specialty specialty, String city, Pageable pageable){
        return doctorRepository.findBySpecialtyAndCity(specialty, city.trim(), 
        pageable).map(DoctorResponse::from);
    }

}
