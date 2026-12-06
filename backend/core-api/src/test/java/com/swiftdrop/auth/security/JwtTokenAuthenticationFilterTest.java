package com.swiftdrop.auth.security;

import com.swiftdrop.auth.domain.User;
import com.swiftdrop.auth.repository.UserRepository;
import io.jsonwebtoken.Claims;
import jakarta.servlet.FilterChain;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.test.context.web.WebAppConfiguration;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class JwtTokenAuthenticationFilterTest {

    private static final String SECRET = "swiftdrop-dev-secret-key-change-me-in-production-min-32-chars!!";

    @Mock
    private UserRepository userRepository;

    @Mock
    private FilterChain filterChain;

    private JwtService jwtService;
    private JwtTokenAuthenticationFilter filter;

    @BeforeEach
    void setUp() {
        SecurityContextHolder.clearContext();
        jwtService = new JwtService(SECRET, 60_000L);
        filter = new JwtTokenAuthenticationFilter(jwtService, userRepository);
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void authenticatesEnabledUserFromEmailClaim() throws Exception {
        String token = jwtService.generateToken(10L, "customer@swiftdrop.lk", "Customer", "CUSTOMER");
        User user = User.builder()
                .id(10L)
                .email("customer@swiftdrop.lk")
                .role("CUSTOMER")
                .enabled(true)
                .build();
        when(userRepository.findByEmail("customer@swiftdrop.lk")).thenReturn(Optional.of(user));

        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization", "Bearer " + token);
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, filterChain);

        var auth = SecurityContextHolder.getContext().getAuthentication();
        assertThat(auth).isNotNull();
        assertThat(auth.getName()).isEqualTo("customer@swiftdrop.lk");
        assertThat(auth.getAuthorities()).extracting(Object::toString).containsExactly("ROLE_CUSTOMER");
        verify(filterChain).doFilter(request, response);
    }

    @Test
    void fallsBackToSubjectWhenEmailClaimIsMissing() throws Exception {
        JwtService mockJwtService = mock(JwtService.class);
        Claims claims = mock(Claims.class);
        when(mockJwtService.validateToken("subject-only-token")).thenReturn(true);
        when(mockJwtService.extractClaims("subject-only-token")).thenReturn(claims);
        when(claims.get("email", String.class)).thenReturn(null);
        when(claims.getSubject()).thenReturn("fallback@swiftdrop.lk");

        User user = User.builder()
                .id(11L)
                .email("fallback@swiftdrop.lk")
                .role("MERCHANT")
                .enabled(true)
                .build();
        when(userRepository.findByEmail("fallback@swiftdrop.lk")).thenReturn(Optional.of(user));

        JwtTokenAuthenticationFilter customFilter = new JwtTokenAuthenticationFilter(mockJwtService, userRepository);
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization", "Bearer subject-only-token");
        MockHttpServletResponse response = new MockHttpServletResponse();

        customFilter.doFilter(request, response, filterChain);

        var auth = SecurityContextHolder.getContext().getAuthentication();
        assertThat(auth).isNotNull();
        assertThat(auth.getName()).isEqualTo("fallback@swiftdrop.lk");
        assertThat(auth.getAuthorities()).extracting(Object::toString).containsExactly("ROLE_MERCHANT");
        verify(filterChain).doFilter(request, response);
    }

    @Test
    void skipsAuthenticationWhenHeaderIsMissingOrNotBearer() throws Exception {
        MockHttpServletRequest missingHeaderRequest = new MockHttpServletRequest();
        filter.doFilter(missingHeaderRequest, new MockHttpServletResponse(), filterChain);
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();

        MockHttpServletRequest blankHeaderRequest = new MockHttpServletRequest();
        blankHeaderRequest.addHeader("Authorization", "   ");
        filter.doFilter(blankHeaderRequest, new MockHttpServletResponse(), filterChain);
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();

        MockHttpServletRequest basicHeaderRequest = new MockHttpServletRequest();
        basicHeaderRequest.addHeader("Authorization", "Basic dXNlcjpwYXNz");
        filter.doFilter(basicHeaderRequest, new MockHttpServletResponse(), filterChain);
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();

        verify(userRepository, never()).findByEmail(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void skipsAuthenticationWhenTokenIsInvalid() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization", "Bearer not-a-valid-token");

        filter.doFilter(request, new MockHttpServletResponse(), filterChain);

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
        verify(userRepository, never()).findByEmail(org.mockito.ArgumentMatchers.any());
        verify(filterChain).doFilter(org.mockito.ArgumentMatchers.eq(request), org.mockito.ArgumentMatchers.any());
    }

    @Test
    void skipsAuthenticationWhenUserDoesNotExistOrIsDisabled() throws Exception {
        String missingUserToken = jwtService.generateToken(12L, "missing@swiftdrop.lk", "Missing", "CUSTOMER");
        when(userRepository.findByEmail("missing@swiftdrop.lk")).thenReturn(Optional.empty());

        MockHttpServletRequest missingReq = new MockHttpServletRequest();
        missingReq.addHeader("Authorization", "Bearer " + missingUserToken);
        filter.doFilter(missingReq, new MockHttpServletResponse(), filterChain);
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();

        String disabledUserToken = jwtService.generateToken(13L, "disabled@swiftdrop.lk", "Disabled", "CUSTOMER");
        User disabledUser = User.builder()
                .id(13L)
                .email("disabled@swiftdrop.lk")
                .role("CUSTOMER")
                .enabled(false)
                .build();
        when(userRepository.findByEmail("disabled@swiftdrop.lk")).thenReturn(Optional.of(disabledUser));

        MockHttpServletRequest disabledReq = new MockHttpServletRequest();
        disabledReq.addHeader("Authorization", "Bearer " + disabledUserToken);
        filter.doFilter(disabledReq, new MockHttpServletResponse(), filterChain);
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }

    @Test
    void catchesUnexpectedExceptionDuringClaimExtractionAndContinuesChain() throws Exception {
        JwtService mockJwtService = mock(JwtService.class);
        when(mockJwtService.validateToken("boom-token")).thenReturn(true);
        when(mockJwtService.extractClaims("boom-token")).thenThrow(new RuntimeException("unexpected failure"));

        JwtTokenAuthenticationFilter customFilter = new JwtTokenAuthenticationFilter(mockJwtService, userRepository);
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization", "Bearer boom-token");
        MockHttpServletResponse response = new MockHttpServletResponse();

        customFilter.doFilter(request, response, filterChain);

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
        verify(filterChain).doFilter(request, response);
    }

    @Test
    void standaloneMockMvcEnforcesAuthenticatedAndAnonymousRequests() throws Exception {
        User activeAdmin = User.builder()
                .id(1L)
                .email("admin@swiftdrop.lk")
                .role("ADMIN")
                .enabled(true)
                .build();
        when(userRepository.findByEmail("admin@swiftdrop.lk")).thenReturn(Optional.of(activeAdmin));

        MockMvc mockMvc = MockMvcBuilders
                .standaloneSetup(new TestController())
                .addFilters(filter)
                .build();

        String validToken = jwtService.generateToken(1L, "admin@swiftdrop.lk", "Admin", "ADMIN");
        mockMvc.perform(get("/api/test/me").header("Authorization", "Bearer " + validToken))
                .andExpect(status().isOk())
                .andExpect(content().string("admin@swiftdrop.lk"));

        SecurityContextHolder.clearContext();

        mockMvc.perform(get("/api/test/me").header("Authorization", "Bearer invalid.jwt"))
                .andExpect(status().isOk())
                .andExpect(content().string("anonymous"));
    }

    @RestController
    static class TestController {
        @GetMapping("/api/test/me")
        public String me() {
            var auth = SecurityContextHolder.getContext().getAuthentication();
            return auth != null ? auth.getName() : "anonymous";
        }
    }

    @Nested
    @ExtendWith(SpringExtension.class)
    @ContextConfiguration(classes = SecuredFilterIntegrationTest.TestConfig.class)
    @WebAppConfiguration
    class SecuredFilterIntegrationTest {

        @Configuration
        @EnableWebMvc
        @EnableWebSecurity
        static class TestConfig {

            @Bean
            UserRepository userRepository() {
                return Mockito.mock(UserRepository.class);
            }

            @Bean
            JwtService jwtService() {
                return new JwtService(SECRET, 60_000L);
            }

            @Bean
            JwtTokenAuthenticationFilter jwtTokenAuthenticationFilter(JwtService jwtService, UserRepository userRepository) {
                return new JwtTokenAuthenticationFilter(jwtService, userRepository);
            }

            @Bean
            SecuredController securedController() {
                return new SecuredController();
            }

            @Bean
            SecurityFilterChain securityFilterChain(
                    HttpSecurity http,
                    JwtTokenAuthenticationFilter jwtFilter) throws Exception {
                http
                        .csrf(AbstractHttpConfigurer::disable)
                        .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                        .exceptionHandling(ex -> ex.authenticationEntryPoint(
                                (req, res, e) -> res.sendError(HttpServletResponse.SC_UNAUTHORIZED)))
                        .authorizeHttpRequests(auth -> auth.anyRequest().authenticated())
                        .addFilterBefore(jwtFilter, UsernamePasswordAuthenticationFilter.class);
                return http.build();
            }
        }

        @RestController
        static class SecuredController {
            @GetMapping("/secured/ping")
            public String ping(Authentication authentication) {
                return authentication.getName();
            }
        }

        @Autowired
        private WebApplicationContext wac;

        @Autowired
        private UserRepository mockedUserRepository;

        @Autowired
        private JwtService realJwtService;

        private MockMvc mockMvc;

        @BeforeEach
        void setUpMockMvc() {
            reset(mockedUserRepository);
            mockMvc = MockMvcBuilders
                    .webAppContextSetup(wac)
                    .apply(springSecurity())
                    .build();
        }

        @Test
        void rejectsMissingDisabledOrUnknownUserAndAllowsEnabledUser() throws Exception {
            User disabledUser = User.builder()
                    .id(2L)
                    .email("locked@swiftdrop.lk")
                    .role("CUSTOMER")
                    .enabled(false)
                    .build();
            User activeUser = User.builder()
                    .id(3L)
                    .email("active@swiftdrop.lk")
                    .role("CUSTOMER")
                    .enabled(true)
                    .build();
            when(mockedUserRepository.findByEmail("locked@swiftdrop.lk")).thenReturn(Optional.of(disabledUser));
            when(mockedUserRepository.findByEmail("active@swiftdrop.lk")).thenReturn(Optional.of(activeUser));

            mockMvc.perform(get("/secured/ping"))
                    .andExpect(status().isUnauthorized());

            String disabledToken = realJwtService.generateToken(2L, "locked@swiftdrop.lk", "Locked", "CUSTOMER");
            mockMvc.perform(get("/secured/ping").header("Authorization", "Bearer " + disabledToken))
                    .andExpect(status().isUnauthorized());

            String activeToken = realJwtService.generateToken(3L, "active@swiftdrop.lk", "Active", "CUSTOMER");
            mockMvc.perform(get("/secured/ping").header("Authorization", "Bearer " + activeToken))
                    .andExpect(status().isOk())
                    .andExpect(content().string("active@swiftdrop.lk"));
        }
    }
}
