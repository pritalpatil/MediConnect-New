package com.mediconnect.mediconnect.auth;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mediconnect.mediconnect.auth.dto.RegisterRequest;
import com.mediconnect.mediconnect.auth.dto.UserResponse;
import com.mediconnect.mediconnect.common.exception.EmailAlreadyExistsException;
import com.mediconnect.mediconnect.user.Role;
import com.mediconnect.mediconnect.user.User;
import com.mediconnect.mediconnect.user.UserRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Transactional
    public UserResponse register(RegisterRequest request) {
        String email = request.email().toLowerCase().trim();
        // 1. Block privilege escalation
        if (request.role() == Role.ADMIN) {
            throw new IllegalArgumentException("Cannot self-register as ADMIN");
        }

        // 2. Friendly duplicate check (DB unique constraint is the real guarantee)
        if (userRepository.existsByEmail(email)) {
            throw new EmailAlreadyExistsException(email);
        }

        // 3. Map DTO → entity
        User user = new User();
        user.setFullName(request.fullName());
        user.setEmail(email);
        user.setPassword(passwordEncoder.encode(request.password()));
        user.setPhone(request.phone());
        user.setRole(request.role());

        // 4. Save and 5. map entity → response
        User saved = userRepository.save(user);
        return UserResponse.from(saved);
    }

}
