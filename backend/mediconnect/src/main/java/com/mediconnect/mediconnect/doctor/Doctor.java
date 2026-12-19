package com.mediconnect.mediconnect.doctor;

import java.math.BigDecimal;

import com.mediconnect.mediconnect.user.User;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "doctors", 
indexes = @Index(name = "idx_doctor_specialty_city", columnList = "specialty, city"))
@Getter
@Setter
@NoArgsConstructor
public class Doctor {

    @Id 
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    //foreign key is user id
    @OneToOne(fetch = FetchType.LAZY, optional=false)
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    private User user;
    
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Specialty specialty;

    @Column(nullable = false)
    private String city;

    @Column(nullable = false)
    private BigDecimal consultationFee;

    @Column(nullable = false)
    private Integer experienceYears;
}
