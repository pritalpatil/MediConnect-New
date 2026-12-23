package com.mediconnect.mediconnect.doctor;

import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

// New idea: pagination. If 5,000 doctors match, 
// sending them all would be slow, and nobody reads 5,000 results. 
// So we send one page at a time:

public interface DoctorRepository extends JpaRepository<Doctor, Long>{
    boolean existsByUserId(Long userId);
    @EntityGraph(attributePaths = "user")
    Page<Doctor> findBySpecialtyAndCity(Specialty specialty, String city, Pageable pageable);
    
    Optional<Doctor> findByUserId(Long userId);
}
