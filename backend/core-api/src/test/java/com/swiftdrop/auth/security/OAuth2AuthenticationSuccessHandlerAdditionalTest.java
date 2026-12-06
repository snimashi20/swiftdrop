package com.swiftdrop.auth.security;

import com.swiftdrop.auth.domain.User;
import com.swiftdrop.auth.repository.UserRepository;
import com.swiftdrop.merchant.domain.Merchant;
import com.swiftdrop.merchant.repository.MerchantRepository;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.security.web.RedirectStrategy;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OAuth2AuthenticationSuccessHandlerAdditionalTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private MerchantRepository merchantRepository;

    @Mock
    private JwtService jwtService;

    @Mock
    private HttpServletRequest request;

    @Mock
    private HttpServletResponse response;

    @Mock
    private Authentication authentication;

    @Mock
    private OAuth2User oAuth2User;

    @Mock
    private RedirectStrategy redirectStrategy;

    private OAuth2AuthenticationSuccessHandler handler;

    @BeforeEach
    void setUp() {
        handler = new OAuth2AuthenticationSuccessHandler(
                userRepository,
                jwtService,
                "http://localhost:5173",
                merchantRepository
        );
        handler.setRedirectStrategy(redirectStrategy);
        lenient().when(authentication.getPrincipal()).thenReturn(oAuth2User);
    }

    @Test
    void rejectsBlankEmailWithMissingEmailRedirect() throws Exception {
        when(oAuth2User.getAttribute("email_verified")).thenReturn(null);
        when(oAuth2User.getAttribute("email")).thenReturn("   ");

        handler.onAuthenticationSuccess(request, response, authentication);

        verify(userRepository, never()).save(any());
        verify(redirectStrategy).sendRedirect(
                request,
                response,
                "http://localhost:5173/login?error=missing_email"
        );
    }

    @Test
    void promotesAdminEmailForBothNewAndExistingUsers() throws Exception {
        when(oAuth2User.getAttribute("email_verified")).thenReturn(true);
        when(oAuth2User.getAttribute("email")).thenReturn("wslrperera@gmail.com");
        when(oAuth2User.getAttribute("name")).thenReturn("");
        when(oAuth2User.getAttribute("sub")).thenReturn("admin-sub");
        when(userRepository.findByEmail("wslrperera@gmail.com")).thenReturn(Optional.empty());
        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            u.setId(1L);
            return u;
        });
        when(jwtService.generateToken(
                eq(1L),
                eq("wslrperera@gmail.com"),
                eq("wslrperera@gmail.com"),
                argThat(role -> "ADMIN".equals(role) || "ROLE_ADMIN".equals(role)),
                eq("ACTIVE")))
                .thenReturn("admin-jwt");

        handler.onAuthenticationSuccess(request, response, authentication);

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());
        assertThat(captor.getValue().getRole()).isIn("ADMIN", "ROLE_ADMIN");
        assertThat(captor.getValue().getFullName()).isEqualTo("wslrperera@gmail.com");
        verify(redirectStrategy).sendRedirect(
                request,
                response,
                "http://localhost:5173/oauth/callback?token=admin-jwt&newUser=true"
        );
    }

    @Test
    void existingUserWithPendingRoleResolvesCustomerViaSessionAndClearsAttributesAndCookie() throws Exception {
        User existing = User.builder()
                .id(50L)
                .email("pending@swiftdrop.lk")
                .fullName("   ")
                .role("PENDING_ROLE")
                .status("PENDING_ROLE")
                .enabled(false)
                .build();

        HttpSession session = mock(HttpSession.class);
        when(oAuth2User.getAttribute("email_verified")).thenReturn(true);
        when(oAuth2User.getAttribute("email")).thenReturn("pending@swiftdrop.lk");
        when(oAuth2User.getAttribute("name")).thenReturn("Resolved Name");
        when(oAuth2User.getAttribute("sub")).thenReturn("sub-50");
        when(request.getSession(false)).thenReturn(session);
        when(session.getAttribute(CustomOAuth2AuthorizationRequestResolver.ROLE_SESSION_ATTRIBUTE))
                .thenReturn("CUSTOMER");
        when(userRepository.findByEmail("pending@swiftdrop.lk")).thenReturn(Optional.of(existing));
        when(userRepository.save(existing)).thenReturn(existing);
        when(jwtService.generateToken(
                eq(50L),
                eq("pending@swiftdrop.lk"),
                eq("Resolved Name"),
                argThat(role -> "CUSTOMER".equals(role) || "ROLE_CUSTOMER".equals(role)),
                eq("ACTIVE")))
                .thenReturn("resolved-jwt");

        handler.onAuthenticationSuccess(request, response, authentication);

        assertThat(existing.getRole()).isIn("CUSTOMER", "ROLE_CUSTOMER");
        assertThat(existing.getStatus()).isEqualTo("ACTIVE");
        assertThat(existing.isEnabled()).isTrue();
        assertThat(existing.getFullName()).isEqualTo("Resolved Name");
        verify(session).removeAttribute(CustomOAuth2AuthorizationRequestResolver.ROLE_SESSION_ATTRIBUTE);
        ArgumentCaptor<Cookie> cookieCaptor = ArgumentCaptor.forClass(Cookie.class);
        verify(response).addCookie(cookieCaptor.capture());
        assertThat(cookieCaptor.getValue().getMaxAge()).isZero();
        verify(redirectStrategy).sendRedirect(
                request,
                response,
                "http://localhost:5173/oauth/callback?token=resolved-jwt&newUser=true"
        );
    }

    @Test
    void existingUserWithPendingRoleSelectingMerchantCreatesMerchantProfileWithFallbackDefaults() throws Exception {
        User existing = User.builder()
                .id(51L)
                .email("biz@swiftdrop.lk")
                .fullName(null)
                .phoneNumber("0779998888")
                .role("PENDING_ROLE")
                .status("PENDING_ROLE")
                .enabled(false)
                .build();

        when(oAuth2User.getAttribute("email_verified")).thenReturn(true);
        when(oAuth2User.getAttribute("email")).thenReturn("biz@swiftdrop.lk");
        when(oAuth2User.getAttribute("name")).thenReturn(null);
        when(oAuth2User.getAttribute("sub")).thenReturn("sub-51");
        when(request.getCookies()).thenReturn(new Cookie[]{
                new Cookie("other_cookie", "ignored"),
                new Cookie(CustomOAuth2AuthorizationRequestResolver.ROLE_COOKIE_NAME, "MERCHANT")
        });
        when(userRepository.findByEmail("biz@swiftdrop.lk")).thenReturn(Optional.of(existing));
        when(userRepository.save(existing)).thenReturn(existing);
        when(merchantRepository.findByUserId(51L)).thenReturn(Optional.empty());
        when(merchantRepository.existsByRegistrationNumber("GOOG-51")).thenReturn(true);

        handler.onAuthenticationSuccess(request, response, authentication);

        assertThat(existing.getRole()).isIn("MERCHANT", "ROLE_MERCHANT");
        assertThat(existing.getStatus()).isEqualTo("PENDING_APPROVAL");
        assertThat(existing.isEnabled()).isFalse();

        ArgumentCaptor<Merchant> merchantCaptor = ArgumentCaptor.forClass(Merchant.class);
        verify(merchantRepository).save(merchantCaptor.capture());
        Merchant savedMerchant = merchantCaptor.getValue();
        assertThat(savedMerchant.getRegistrationNumber()).startsWith("GOOG-51-");
        assertThat(savedMerchant.getBusinessName()).isEqualTo("Google Merchant Store");
        assertThat(savedMerchant.getContactName()).isEqualTo("Google Merchant");
        assertThat(savedMerchant.getContactPhone()).isEqualTo("0779998888");
        verify(redirectStrategy).sendRedirect(
                request,
                response,
                "http://localhost:5173/oauth/callback?error=PendingAdminApproval"
        );
    }

    @Test
    void existingPendingMerchantDoesNotDuplicateExistingMerchantRecord() throws Exception {
        User existingPending = User.builder()
                .id(52L)
                .email("already@swiftdrop.lk")
                .fullName("Existing Biz")
                .role("ROLE_MERCHANT")
                .status("PENDING_APPROVAL")
                .enabled(false)
                .build();

        when(oAuth2User.getAttribute("email_verified")).thenReturn(true);
        when(oAuth2User.getAttribute("email")).thenReturn("already@swiftdrop.lk");
        when(oAuth2User.getAttribute("name")).thenReturn("Existing Biz");
        when(oAuth2User.getAttribute("sub")).thenReturn("sub-52");
        when(userRepository.findByEmail("already@swiftdrop.lk")).thenReturn(Optional.of(existingPending));
        when(userRepository.save(existingPending)).thenReturn(existingPending);
        when(merchantRepository.findByUserId(52L)).thenReturn(Optional.of(Merchant.builder().id(9L).build()));

        handler.onAuthenticationSuccess(request, response, authentication);

        verify(merchantRepository, never()).save(any());
        verify(redirectStrategy).sendRedirect(
                request,
                response,
                "http://localhost:5173/oauth/callback?error=PendingAdminApproval"
        );
    }

    @Test
    void existingRejectedUserIsRedirectedToAccountDisabled() throws Exception {
        User rejected = User.builder()
                .id(53L)
                .email("rejected@swiftdrop.lk")
                .fullName("Rejected User")
                .role("ROLE_CUSTOMER")
                .status("REJECTED")
                .enabled(true)
                .build();

        when(oAuth2User.getAttribute("email_verified")).thenReturn(true);
        when(oAuth2User.getAttribute("email")).thenReturn("rejected@swiftdrop.lk");
        when(oAuth2User.getAttribute("name")).thenReturn("Rejected User");
        when(oAuth2User.getAttribute("sub")).thenReturn("sub-53");
        when(userRepository.findByEmail("rejected@swiftdrop.lk")).thenReturn(Optional.of(rejected));
        when(userRepository.save(rejected)).thenReturn(rejected);

        handler.onAuthenticationSuccess(request, response, authentication);

        verify(jwtService, never()).generateToken(any(), any(), any(), any(), any());
        verify(redirectStrategy).sendRedirect(
                request,
                response,
                "http://localhost:5173/login?error=account_disabled"
        );
    }

    @Test
    void existingAdminEmailGetsPromotedAndThreeArgConstructorHandlesNullMerchantRepo() throws Exception {
        OAuth2AuthenticationSuccessHandler threeArgHandler = new OAuth2AuthenticationSuccessHandler(
                userRepository,
                jwtService,
                "http://localhost:5173"
        );
        threeArgHandler.setRedirectStrategy(redirectStrategy);

        User adminUser = User.builder()
                .id(54L)
                .email("wslrperera@gmail.com")
                .fullName("Admin Owner")
                .role("ROLE_CUSTOMER")
                .status("PENDING_APPROVAL")
                .enabled(false)
                .build();

        when(oAuth2User.getAttribute("email_verified")).thenReturn(true);
        when(oAuth2User.getAttribute("email")).thenReturn("wslrperera@gmail.com");
        when(oAuth2User.getAttribute("name")).thenReturn("Admin Owner");
        when(oAuth2User.getAttribute("sub")).thenReturn("sub-54");
        when(userRepository.findByEmail("wslrperera@gmail.com")).thenReturn(Optional.of(adminUser));
        when(userRepository.save(adminUser)).thenReturn(adminUser);
        when(jwtService.generateToken(
                eq(54L),
                eq("wslrperera@gmail.com"),
                eq("Admin Owner"),
                argThat(role -> "ADMIN".equals(role) || "ROLE_ADMIN".equals(role)),
                eq("ACTIVE")))
                .thenReturn("promoted-admin-jwt");

        threeArgHandler.onAuthenticationSuccess(request, response, authentication);

        assertThat(adminUser.getRole()).isIn("ADMIN", "ROLE_ADMIN");
        assertThat(adminUser.getStatus()).isEqualTo("ACTIVE");
        assertThat(adminUser.isEnabled()).isTrue();
        verify(redirectStrategy).sendRedirect(
                eq(request),
                eq(response),
                eq("http://localhost:5173/oauth/callback?token=promoted-admin-jwt")
        );
    }
}

