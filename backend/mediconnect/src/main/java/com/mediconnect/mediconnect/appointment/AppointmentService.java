package com.mediconnect.mediconnect.appointment;

import java.time.Instant;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mediconnect.mediconnect.appointment.dto.AppointmentResponse;
import com.mediconnect.mediconnect.appointment.dto.CreateSlotRequest;
import com.mediconnect.mediconnect.appointment.dto.SlotResponse;
import com.mediconnect.mediconnect.common.exception.ConflictException;
import com.mediconnect.mediconnect.common.exception.NotFoundException;
import com.mediconnect.mediconnect.doctor.Doctor;
import com.mediconnect.mediconnect.doctor.DoctorRepository;
import com.mediconnect.mediconnect.user.UserRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class AppointmentService {
    private final DoctorRepository doctorRepository;
    private final TimeSlotRepository slotRepository;
    private final UserRepository userRepository;
    private final AppointmentRepository appointmentRepository;

    @Transactional
    public SlotResponse createSlot(Long userId, CreateSlotRequest request){
        Doctor doctor = doctorRepository.findByUserId(userId)
                .orElseThrow(() -> new NotFoundException("Create your doctor profile first"));


        if (slotRepository.existsByDoctorIdAndStartTime(doctor.getId(), 
        request.startTime())){
            throw new ConflictException("You already have a slot at this time");
        }

        TimeSlot slot = new TimeSlot();
        slot.setDoctor(doctor);
        slot.setStartTime(request.startTime());
        slot.setEndTime(request.startTime().plusSeconds(request.durationMinutes() * 60L));
        return SlotResponse.from(slotRepository.save(slot));
    }

    @Transactional(readOnly = true)
    public List<SlotResponse> getAvailableSlots(Long doctorId) {
        return slotRepository
                .findByDoctorIdAndStatusAndStartTimeAfterOrderByStartTime(doctorId, SlotStatus.AVAILABLE, Instant.now())
                .stream()
                .map(SlotResponse::from)
                .toList();
    }

    @Transactional
    public AppointmentResponse book(Long patientId, Long slotId){
        TimeSlot slot = slotRepository.findById(slotId)
            .orElseThrow(() -> new NotFoundException("Slot not found"));

        if(slot.getStatus() != SlotStatus.AVAILABLE){
            throw new ConflictException("Slot is already booked");
        }

        if(slot.getStartTime().isBefore(Instant.now())){
            throw new ConflictException("Cannot book a slot in the past");
        }

        slot.setStatus(SlotStatus.BOOKED);   // @Version checks this at commit
        slotRepository.saveAndFlush(slot);   // run the UPDATE + version check NOW, before the INSERT
        
        Appointment appointment = new Appointment();
        appointment.setSlot(slot);
        appointment.setPatient(userRepository.getReferenceById(patientId));

        return AppointmentResponse.from(appointmentRepository.save(appointment));
    }

    @Transactional
    public AppointmentResponse cancel(Long patientId, Long appointmentId){
        Appointment appointment = appointmentRepository.findById(appointmentId)
        .filter(a -> a.getPatient().getId().equals(patientId))
                .orElseThrow(() -> new NotFoundException("Appointment not found"));

        if(appointment.getStatus() == Appointment.Status.CANCELLED){
                throw new ConflictException("Appointment is already cancelled");

        }

        appointment.setStatus(Appointment.Status.CANCELLED);
        appointment.getSlot().setStatus(SlotStatus.AVAILABLE);

        return AppointmentResponse.from(appointment);
    }

    // Patient's booking history, newest first
    @Transactional(readOnly = true)
    public List<AppointmentResponse> getMyAppointments(Long patientId) {
        return appointmentRepository.findByPatientIdOrderByCreatedAtDesc(patientId)
                .stream()
                .map(AppointmentResponse::from)
                .toList();
    }


}
