package com.mediconnect.mediconnect.auth;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.mediconnect.mediconnect.auth.dto.AuthResponse;
import com.mediconnect.mediconnect.auth.dto.LoginRequest;
import com.mediconnect.mediconnect.auth.dto.RegisterRequest;
import com.mediconnect.mediconnect.auth.dto.UserResponse;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;


@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {
    private final AuthService authService;

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public UserResponse register(@Valid @RequestBody RegisterRequest request){
        return authService.register(request);
    }

    @PostMapping("/login")
    public AuthResponse postMethodName(@Valid @RequestBody LoginRequest loginRequest) {
        //TODO: process POST request
        
        return authService.login(loginRequest);
    }
    
}
