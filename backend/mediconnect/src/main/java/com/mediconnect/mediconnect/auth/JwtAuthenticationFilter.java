package com.mediconnect.mediconnect.auth;

import com.mediconnect.mediconnect.user.Role;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;
//Read the token, check it, tell Spring who the caller is, and pass the request on.
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtService jwtService;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        // A. Read the header
        String header = request.getHeader("Authorization");

        if (header != null && header.startsWith("Bearer ")) {
            try {
                // B. Check the token and read the data inside it
                Claims claims = jwtService.parseToken(header.substring(7));

                // C. Build the logged-in user
                AuthUser user = new AuthUser(
                        claims.get("userId", Long.class),
                        claims.getSubject(),
                        Role.valueOf(claims.get("role", String.class)));

                // D. Tell Spring Security who is calling
                var authorities = List.of(new SimpleGrantedAuthority("ROLE_" + user.role().name()));
                SecurityContextHolder.getContext().setAuthentication(
                        new UsernamePasswordAuthenticationToken(user, null, authorities));
            } catch (JwtException | IllegalArgumentException e) {
                // E. Bad token: treat the caller as not logged in
                SecurityContextHolder.clearContext();
            }
        }

        // F. Pass the request on
        chain.doFilter(request, response);
    }
}