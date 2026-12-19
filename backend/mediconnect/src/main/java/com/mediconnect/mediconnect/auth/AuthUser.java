package com.mediconnect.mediconnect.auth;

import com.mediconnect.mediconnect.user.Role;

public record AuthUser(Long id, String email, Role role) {

}
