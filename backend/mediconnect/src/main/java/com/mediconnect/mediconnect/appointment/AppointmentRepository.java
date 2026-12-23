package com.mediconnect.mediconnect.appointment;

import java.util.List;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AppointmentRepository extends JpaRepository<Appointment, Long>{
    @EntityGraph(attributePaths = {"slot", "slot.doctor", "slot.doctor.user"})
    List<Appointment> findByPatientIdOrderByCreatedAtDesc(Long patientId);
}
