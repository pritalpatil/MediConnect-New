package com.mediconnect.mediconnect.appointment;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.mediconnect.mediconnect.appointment.dto.AppointmentResponse;
import com.mediconnect.mediconnect.appointment.dto.CreateSlotRequest;
import com.mediconnect.mediconnect.appointment.dto.SlotResponse;
import com.mediconnect.mediconnect.auth.AuthUser;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class AppointmentController {
    
    private final AppointmentService appointmentService;

    public record BookRequest(@NotNull Long slotId) {}

    @PostMapping("/doctors/me/slots")
    @PreAuthorize("hasRole('DOCTOR')")
    @ResponseStatus(HttpStatus.CREATED)
    public SlotResponse createSlot(@AuthenticationPrincipal AuthUser user,
        @Valid @RequestBody CreateSlotRequest request){

        return appointmentService.createSlot(user.id(), request);
    }

    // Anyone logged in can see a doctor's free slots
    @GetMapping("/doctors/{doctorId}/slots")
    public List<SlotResponse> availableSlots(@PathVariable Long doctorId) {
        return appointmentService.getAvailableSlots(doctorId);
    }
    
    @PostMapping("/appointments")  
    @PreAuthorize("hasRole('PATIENT')")
    @ResponseStatus(HttpStatus.CREATED)
    public AppointmentResponse book(@AuthenticationPrincipal AuthUser user,
                                    @Valid @RequestBody BookRequest request) {
        return appointmentService.book(user.id(), request.slotId());
    }

    // Patient cancels their appointment
    @PatchMapping("/appointments/{id}/cancel")
    @PreAuthorize("hasRole('PATIENT')")
    public AppointmentResponse cancel(@AuthenticationPrincipal AuthUser user,
                                      @PathVariable Long id) {
        return appointmentService.cancel(user.id(), id);
    }

    // Patient's own appointments
    @GetMapping("/appointments/me")
    @PreAuthorize("hasRole('PATIENT')")
    public List<AppointmentResponse> myAppointments(@AuthenticationPrincipal AuthUser user) {
        return appointmentService.getMyAppointments(user.id());
    }

}
