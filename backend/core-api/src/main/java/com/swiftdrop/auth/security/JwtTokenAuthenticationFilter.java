package com.swiftdrop.auth.security;

import com.swiftdrop.auth.domain.Role;
import com.swiftdrop.auth.domain.User;
import com.swiftdrop.auth.repository.UserRepository;
import io.jsonwebtoken.Claims;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;
import java.util.Optional;

@Slf4j
@RequiredArgsConstructor
public class JwtTokenAuthenticationFilter extends OncePerRequestFilter {

    private final JwtService jwtService;
    private final UserRepository userRepository;

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {

        String authHeader = request.getHeader("Authorization");

        if (StringUtils.hasText(authHeader) && authHeader.startsWith("Bearer ")) {
            String token = authHeader.substring(7).trim();

            if (jwtService.validateToken(token)) {
                try {
                    Claims claims = jwtService.extractClaims(token);
                    String email = claims.get("email", String.class);
                    if (email == null) {
                        email = claims.getSubject();
                    }

                    Optional<User> userOpt = userRepository.findByEmail(email);

                    if (userOpt.isPresent()) {
                        User user = userOpt.get();
                        if (user.isEnabled()) {
                            UsernamePasswordAuthenticationToken authentication =
                                    new UsernamePasswordAuthenticationToken(
                                            user.getEmail(),
                                            null,
                                            // Role.strip first: a row stored as "ROLE_CUSTOMER"
                                            // would otherwise become "ROLE_ROLE_CUSTOMER" and fail
                                            // every hasRole check.
                                            List.of(new SimpleGrantedAuthority(
                                                    "ROLE_" + Role.strip(user.getRole())))
                                    );
                            SecurityContextHolder.getContext().setAuthentication(authentication);
                        } else {
                            log.warn("Authenticated user {} is disabled", email);
                        }
                    }
                } catch (Exception e) {
                    log.error("Failed to authenticate user from JWT token: {}", e.getMessage());
                }
            }
        }

        filterChain.doFilter(request, response);
    }
}
