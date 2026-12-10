package com.swiftdrop.service;

import com.swiftdrop.auth.domain.User;
import com.swiftdrop.auth.repository.UserRepository;
import com.swiftdrop.common.exception.ConflictException;
import com.swiftdrop.common.exception.NotFoundException;
import com.swiftdrop.courier.domain.CourierApplication;
import com.swiftdrop.courier.domain.CourierApplicationStatus;
import com.swiftdrop.courier.repository.CourierApplicationRepository;
import com.swiftdrop.dto.auth.AuthResponse;
import com.swiftdrop.dto.auth.LoginRequest;
import com.swiftdrop.dto.auth.RegisterRequest;
import com.swiftdrop.merchant.domain.Merchant;
import com.swiftdrop.merchant.domain.MerchantStatus;
import com.swiftdrop.merchant.repository.MerchantRepository;
import com.swiftdrop.security.JwtTokenProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceAdditionalTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private JwtTokenProvider tokenProvider;

    @Mock
    private AuthenticationManager authenticationManager;

    @Mock
    private MerchantRepository merchantRepository;

    @Mock
    private CourierApplicationRepository courierApplicationRepository;

    private AuthService authService;

    @BeforeEach
    void setUp() {
        authService = new AuthService(
                userRepository,
                passwordEncoder,
                tokenProvider,
                authenticationManager,
                merchantRepository,
                courierApplicationRepository
        );
    }

    @Test
    void register_throwsConflictWhenEmailAlreadyExists() {
        RegisterRequest request = new RegisterRequest("Alex", "alex@example.com", "password", "CUSTOMER");
        when(userRepository.existsByEmailIgnoreCase("alex@example.com")).thenReturn(true);

        assertThatThrownBy(() -> authService.register(request))
                .isInstanceOf(ConflictException.class)
                .hasMessage("Email is already registered");

        verify(userRepository, never()).save(any());
    }

    @Test
    void register_defaultsNullOrBlankRoleAndStripsRolePrefix() {
        when(userRepository.existsByEmailIgnoreCase(any())).thenReturn(false);
        when(passwordEncoder.encode("password")).thenReturn("hashed");
        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            u.setId(1L);
            return u;
        });
        when(tokenProvider.generateToken(1L, "blank@example.com", Set.of("CUSTOMER"), "ACTIVE"))
                .thenReturn("tok-1");
        when(tokenProvider.generateToken(1L, "prefixed@example.com", Set.of("CUSTOMER"), "ACTIVE"))
                .thenReturn("tok-2");

        AuthResponse blankRoleResp = authService.register(
                new RegisterRequest("Blank Role", "blank@example.com", "password", "   "));
        AuthResponse prefixedRoleResp = authService.register(
                new RegisterRequest("Prefixed Role", "prefixed@example.com", "password", "ROLE_CUSTOMER"));

        assertThat(blankRoleResp.roles()).containsExactly("CUSTOMER");
        assertThat(blankRoleResp.status()).isEqualTo("ACTIVE");
        assertThat(prefixedRoleResp.roles()).containsExactly("CUSTOMER");
        assertThat(prefixedRoleResp.token()).isEqualTo("tok-2");
    }

    @Test
    void register_createsPendingMerchantAndCourierProfilesWhenMissing() {
        when(userRepository.existsByEmailIgnoreCase(any())).thenReturn(false);
        when(passwordEncoder.encode("password")).thenReturn("hashed");
        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            u.setId("MERCHANT".equals(u.getRole()) ? 10L : 11L);
            return u;
        });
        when(merchantRepository.findByUserId(10L)).thenReturn(Optional.empty());
        when(courierApplicationRepository.findByUserId(11L)).thenReturn(Optional.empty());
        when(tokenProvider.generateToken(10L, "biz@example.com", Set.of("MERCHANT"), "PENDING_APPROVAL"))
                .thenReturn("merchant-tok");
        when(tokenProvider.generateToken(11L, "rider@example.com", Set.of("COURIER"), "PENDING_APPROVAL"))
                .thenReturn("courier-tok");

        AuthResponse merchantResp = authService.register(
                new RegisterRequest("Acme", "biz@example.com", "password", "MERCHANT"));
        AuthResponse courierResp = authService.register(
                new RegisterRequest("Rider One", "rider@example.com", "password", "COURIER"));

        assertThat(merchantResp.token()).isEqualTo("merchant-tok");
        assertThat(courierResp.token()).isEqualTo("courier-tok");

        ArgumentCaptor<Merchant> merchantCaptor = ArgumentCaptor.forClass(Merchant.class);
        verify(merchantRepository).save(merchantCaptor.capture());
        assertThat(merchantCaptor.getValue().getStatus()).isEqualTo(MerchantStatus.PENDING);
        assertThat(merchantCaptor.getValue().getBusinessName()).isEqualTo("Acme's Store");
        assertThat(merchantCaptor.getValue().getContactPhone()).isEqualTo("0770000000");

        ArgumentCaptor<CourierApplication> courierCaptor = ArgumentCaptor.forClass(CourierApplication.class);
        verify(courierApplicationRepository).save(courierCaptor.capture());
        assertThat(courierCaptor.getValue().getStatus()).isEqualTo(CourierApplicationStatus.PENDING);
        assertThat(courierCaptor.getValue().getFullName()).isEqualTo("Rider One");
    }

    @Test
    void register_skipsCreatingDuplicateMerchantOrCourierApplicationAndSupportsFiveArgConstructor() {
        AuthService fiveArgService = new AuthService(
                userRepository, passwordEncoder, tokenProvider, authenticationManager, merchantRepository);
        when(userRepository.existsByEmailIgnoreCase(any())).thenReturn(false);
        when(passwordEncoder.encode("password")).thenReturn("hashed");
        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            u.setId(20L);
            return u;
        });
        when(merchantRepository.findByUserId(20L)).thenReturn(Optional.of(Merchant.builder().id(1L).build()));
        when(tokenProvider.generateToken(20L, "existing@example.com", Set.of("MERCHANT"), "PENDING_APPROVAL"))
                .thenReturn("tok");

        fiveArgService.register(new RegisterRequest("Owner", "existing@example.com", "password", "MERCHANT"));

        verify(merchantRepository, never()).save(any());
        verify(courierApplicationRepository, never()).save(any());
    }

    @Test
    void login_rejectsUnknownUserWrongPasswordInactiveAndDisabledAccounts() {
        when(userRepository.findByEmailIgnoreCase("missing@example.com")).thenReturn(Optional.empty());
        assertThatThrownBy(() -> authService.login(new LoginRequest("  MISSING@example.com ", "pw")))
                .isInstanceOf(BadCredentialsException.class)
                .hasMessage("Invalid email or password");

        User wrongPwUser = User.builder()
                .id(1L)
                .email("user@example.com")
                .passwordHash("encoded")
                .role("CUSTOMER")
                .status("ACTIVE")
                .enabled(true)
                .build();
        when(userRepository.findByEmailIgnoreCase("user@example.com")).thenReturn(Optional.of(wrongPwUser));
        when(passwordEncoder.matches("wrong", "encoded")).thenReturn(false);
        assertThatThrownBy(() -> authService.login(new LoginRequest("user@example.com", "wrong")))
                .isInstanceOf(BadCredentialsException.class);

        User inactiveUser = User.builder()
                .id(2L)
                .email("inactive@example.com")
                .passwordHash("encoded")
                .role("CUSTOMER")
                .status("INACTIVE")
                .enabled(true)
                .build();
        when(userRepository.findByEmailIgnoreCase("inactive@example.com")).thenReturn(Optional.of(inactiveUser));
        when(passwordEncoder.matches("pw", "encoded")).thenReturn(true);
        assertThatThrownBy(() -> authService.login(new LoginRequest("inactive@example.com", "pw")))
                .isInstanceOf(DisabledException.class);

        User disabledUser = User.builder()
                .id(3L)
                .email("disabled@example.com")
                .passwordHash("encoded")
                .role("CUSTOMER")
                .status("ACTIVE")
                .enabled(false)
                .build();
        when(userRepository.findByEmailIgnoreCase("disabled@example.com")).thenReturn(Optional.of(disabledUser));
        assertThatThrownBy(() -> authService.login(new LoginRequest("disabled@example.com", "pw")))
                .isInstanceOf(DisabledException.class);
    }

    @Test
    void login_authenticatesUserWithNullPasswordHashThroughAuthenticationManager() {
        User oauthUser = User.builder()
                .id(30L)
                .email("oauth@example.com")
                .fullName("OAuth User")
                .passwordHash(null)
                .role("CUSTOMER")
                .status("ACTIVE")
                .enabled(true)
                .build();
        when(userRepository.findByEmailIgnoreCase("oauth@example.com")).thenReturn(Optional.of(oauthUser));
        when(authenticationManager.authenticate(any(UsernamePasswordAuthenticationToken.class)))
                .thenReturn(new UsernamePasswordAuthenticationToken(oauthUser, null, oauthUser.getAuthorities()));
        when(tokenProvider.generateToken(30L, "oauth@example.com", Set.of("CUSTOMER"), "ACTIVE"))
                .thenReturn("oauth-tok");

        AuthResponse response = authService.login(new LoginRequest("oauth@example.com", "pw"));

        assertThat(response.token()).isEqualTo("oauth-tok");
        verify(passwordEncoder, never()).matches(any(), any());
    }

    @Test
    void selectRole_validatesAuthenticationAndHandlesAllRolesAndBlankUserDetails() {
        assertThatThrownBy(() -> authService.selectRole(null, "CUSTOMER"))
                .isInstanceOf(BadCredentialsException.class);

        Authentication nullNameAuth = mock(Authentication.class);
        when(nullNameAuth.getName()).thenReturn(null);
        assertThatThrownBy(() -> authService.selectRole(nullNameAuth, "CUSTOMER"))
                .isInstanceOf(BadCredentialsException.class);

        Authentication missingUserAuth = mock(Authentication.class);
        when(missingUserAuth.getName()).thenReturn("ghost@example.com");
        when(userRepository.findByEmailIgnoreCase("ghost@example.com")).thenReturn(Optional.empty());
        assertThatThrownBy(() -> authService.selectRole(missingUserAuth, "CUSTOMER"))
                .isInstanceOf(NotFoundException.class);

        // Customer role -> ACTIVE & enabled
        User customerUser = User.builder()
                .id(40L)
                .email("cust@example.com")
                .fullName("Cust")
                .role("PENDING_ROLE")
                .status("PENDING_ROLE")
                .enabled(false)
                .build();
        Authentication custAuth = mock(Authentication.class);
        when(custAuth.getName()).thenReturn("  CUST@example.com ");
        when(userRepository.findByEmailIgnoreCase("cust@example.com")).thenReturn(Optional.of(customerUser));
        when(userRepository.save(customerUser)).thenReturn(customerUser);
        when(tokenProvider.generateToken(40L, "cust@example.com", Set.of("CUSTOMER"), "ACTIVE"))
                .thenReturn("cust-jwt");

        AuthResponse custResp = authService.selectRole(custAuth, "CUSTOMER");
        assertThat(custResp.status()).isEqualTo("ACTIVE");
        assertThat(customerUser.isEnabled()).isTrue();

        // Merchant with blank fullName + non-null phone -> creates pending merchant with fallback store name
        User merchantUser = User.builder()
                .id(41L)
                .email("m@example.com")
                .fullName("   ")
                .phoneNumber("0719999999")
                .role("PENDING_ROLE")
                .status("PENDING_ROLE")
                .enabled(false)
                .build();
        Authentication merchantAuth = mock(Authentication.class);
        when(merchantAuth.getName()).thenReturn("m@example.com");
        when(userRepository.findByEmailIgnoreCase("m@example.com")).thenReturn(Optional.of(merchantUser));
        when(userRepository.save(merchantUser)).thenReturn(merchantUser);
        when(merchantRepository.findByUserId(41L)).thenReturn(Optional.empty());
        when(tokenProvider.generateToken(41L, "m@example.com", Set.of("MERCHANT"), "PENDING_APPROVAL"))
                .thenReturn("merch-jwt");

        AuthResponse merchResp = authService.selectRole(merchantAuth, "MERCHANT");
        assertThat(merchResp.status()).isEqualTo("PENDING_APPROVAL");
        assertThat(merchantUser.isEnabled()).isFalse();
        ArgumentCaptor<Merchant> mCaptor = ArgumentCaptor.forClass(Merchant.class);
        verify(merchantRepository).save(mCaptor.capture());
        assertThat(mCaptor.getValue().getBusinessName()).isEqualTo("Store");
        assertThat(mCaptor.getValue().getContactPhone()).isEqualTo("0719999999");

        // Courier with blank fullName -> creates pending courier application falling back to email
        User courierUser = User.builder()
                .id(42L)
                .email("c@example.com")
                .fullName("")
                .role("PENDING_ROLE")
                .status("PENDING_ROLE")
                .enabled(false)
                .build();
        Authentication courierAuth = mock(Authentication.class);
        when(courierAuth.getName()).thenReturn("c@example.com");
        when(userRepository.findByEmailIgnoreCase("c@example.com")).thenReturn(Optional.of(courierUser));
        when(userRepository.save(courierUser)).thenReturn(courierUser);
        when(courierApplicationRepository.findByUserId(42L)).thenReturn(Optional.empty());
        when(tokenProvider.generateToken(42L, "c@example.com", Set.of("COURIER"), "PENDING_APPROVAL"))
                .thenReturn("cour-jwt");

        AuthResponse courResp = authService.selectRole(courierAuth, "COURIER");
        assertThat(courResp.status()).isEqualTo("PENDING_APPROVAL");
        ArgumentCaptor<CourierApplication> cCaptor = ArgumentCaptor.forClass(CourierApplication.class);
        verify(courierApplicationRepository).save(cCaptor.capture());
        assertThat(cCaptor.getValue().getFullName()).isEqualTo("c@example.com");

        // Disallowed role -> IllegalArgumentException
        assertThatThrownBy(() -> authService.selectRole(custAuth, "ADMIN"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Unauthorized self-registration role");
    }

    @Test
    void selectRole_skipsDuplicateCourierApplicationWhenAlreadyPresentAndSupportsFourArgConstructor() {
        AuthService fourArgService = new AuthService(
                userRepository, passwordEncoder, tokenProvider, authenticationManager);
        User user = User.builder().id(50L).email("four@example.com").fullName("Four").build();
        Authentication auth = mock(Authentication.class);
        when(auth.getName()).thenReturn("four@example.com");
        when(userRepository.findByEmailIgnoreCase("four@example.com")).thenReturn(Optional.of(user));
        when(userRepository.save(user)).thenReturn(user);
        when(tokenProvider.generateToken(50L, "four@example.com", Set.of("COURIER"), "PENDING_APPROVAL"))
                .thenReturn("four-jwt");

        AuthResponse response = fourArgService.selectRole(auth, "COURIER");
        assertThat(response.token()).isEqualTo("four-jwt");

        // With 6-arg service, existing courier application is not duplicated
        when(courierApplicationRepository.findByUserId(50L))
                .thenReturn(Optional.of(CourierApplication.builder().id(99L).build()));
        authService.selectRole(auth, "COURIER");
        verify(courierApplicationRepository, never()).save(any());
    }
}

