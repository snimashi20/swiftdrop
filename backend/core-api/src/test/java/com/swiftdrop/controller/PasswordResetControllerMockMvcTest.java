package com.swiftdrop.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.swiftdrop.common.exception.BadRequestException;
import com.swiftdrop.common.exception.GlobalExceptionHandler;
import com.swiftdrop.common.exception.NotFoundException;
import com.swiftdrop.dto.auth.ForgotPasswordRequest;
import com.swiftdrop.dto.auth.PasswordResetResponse;
import com.swiftdrop.dto.auth.ResetPasswordRequest;
import com.swiftdrop.dto.auth.VerifyResetCodeRequest;
import com.swiftdrop.service.PasswordResetService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.test.context.web.WebAppConfiguration;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;

import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(SpringExtension.class)
@ContextConfiguration(classes = {
        PasswordResetControllerMockMvcTest.TestConfig.class,
        PasswordResetController.class,
        GlobalExceptionHandler.class
})
@WebAppConfiguration
class PasswordResetControllerMockMvcTest {

    @Configuration
    @EnableWebMvc
    @EnableWebSecurity
    static class TestConfig {

        @Bean
        public PasswordResetService passwordResetService() {
            return Mockito.mock(PasswordResetService.class);
        }

        @Bean
        public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
            http
                    .csrf(AbstractHttpConfigurer::disable)
                    .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                    .authorizeHttpRequests(auth -> auth
                            .requestMatchers("/api/v1/auth/**").permitAll()
                            .anyRequest().authenticated()
                    );
            return http.build();
        }
    }

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private PasswordResetService passwordResetService;

    private MockMvc mockMvc;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        reset(passwordResetService);
        mockMvc = MockMvcBuilders
                .webAppContextSetup(context)
                .apply(springSecurity())
                .build();
        objectMapper = new ObjectMapper();
    }

    @Test
    void forgotPassword_returns200WhenUserExists() throws Exception {
        when(passwordResetService.sendResetCode("alex@example.com"))
                .thenReturn(new PasswordResetResponse(true, "Verification code sent to alex@example.com", "alex@example.com", 600, 30));

        mockMvc.perform(post("/api/v1/auth/forgot-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ForgotPasswordRequest("alex@example.com"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.email").value("alex@example.com"));
    }

    @Test
    void forgotPassword_returns404WhenEmailNotFound() throws Exception {
        when(passwordResetService.sendResetCode("missing@example.com"))
                .thenThrow(new NotFoundException("No account found with this email address"));

        mockMvc.perform(post("/api/v1/auth/forgot-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ForgotPasswordRequest("missing@example.com"))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("No account found with this email address"));
    }

    @Test
    void forgotPassword_returns503WhenEmailDeliveryFails() throws Exception {
        when(passwordResetService.sendResetCode("alex@example.com"))
                .thenThrow(new PasswordResetService.EmailDeliveryException("Email service is not configured."));

        mockMvc.perform(post("/api/v1/auth/forgot-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ForgotPasswordRequest("alex@example.com"))))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.code").value("EMAIL_DELIVERY_ERROR"))
                .andExpect(jsonPath("$.message").value("Email service is not configured."));
    }

    @Test
    void verifyResetCode_returns400OnInvalidCode() throws Exception {
        when(passwordResetService.verifyResetCode("alex@example.com", "111111"))
                .thenThrow(new BadRequestException("Invalid verification code."));

        mockMvc.perform(post("/api/v1/auth/verify-reset-code")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new VerifyResetCodeRequest("alex@example.com", "111111"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Invalid verification code."));
    }

    @Test
    void resetPassword_returns200WhenValid() throws Exception {
        when(passwordResetService.resetPassword("alex@example.com", "123456", "NewPassword123"))
                .thenReturn(new PasswordResetResponse(true, "Your password has been reset successfully."));

        mockMvc.perform(post("/api/v1/auth/reset-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ResetPasswordRequest("alex@example.com", "123456", "NewPassword123"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message").value("Your password has been reset successfully."));
    }
}

