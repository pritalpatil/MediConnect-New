package com.mediconnect.mediconnect.appointment;

import java.time.Instant;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface TimeSlotRepository extends JpaRepository<TimeSlot, Long>{
    boolean existsByDoctorIdAndStartTime(Long doctorId, Instant startTime);
    List<TimeSlot> findByDoctorIdAndStatusAndStartTimeAfterOrderByStartTime(
            Long doctorId, SlotStatus status, Instant after);
    
}
