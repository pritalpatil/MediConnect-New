package com.mediconnect.mediconnect.auth.dto;

import com.mediconnect.mediconnect.user.Role;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
// @NotBlank rejects null, "" and " ".
// @Email rejects text that isn't in email format, like "abc".

public record RegisterRequest(
    @NotBlank String fullName,
    @NotBlank @Email String email,
    @NotBlank @Size(min = 8, message = "Password must be at least 8 characters") String password,
    String phone,
    @NotNull Role role
) {}
