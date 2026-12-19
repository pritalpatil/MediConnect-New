package com.mediconnect.mediconnect.doctor;

import com.mediconnect.mediconnect.auth.AuthUser;
import com.mediconnect.mediconnect.doctor.dto.CreateDoctorRequest;
import com.mediconnect.mediconnect.doctor.dto.DoctorResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/doctors")
@RequiredArgsConstructor
public class DoctorController {

    private final DoctorService doctorService;

    @PostMapping
    @PreAuthorize("hasRole('DOCTOR')")
    @ResponseStatus(HttpStatus.CREATED)
    public DoctorResponse createProfile(@AuthenticationPrincipal AuthUser user,
                                        @Valid @RequestBody CreateDoctorRequest request) {
        return doctorService.createProfile(user.id(), request);
    }

    @GetMapping
    public Page<DoctorResponse> search(@RequestParam Specialty specialty,
                                   @RequestParam String city,
                                   @PageableDefault(size = 10, sort = "consultationFee") Pageable pageable) {
        return doctorService.search(specialty, city, pageable);
    }   
}