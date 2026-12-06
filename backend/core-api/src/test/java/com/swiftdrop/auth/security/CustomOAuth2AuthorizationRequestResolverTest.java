package com.swiftdrop.auth.security;

import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.registration.InMemoryClientRegistrationRepository;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.endpoint.OAuth2AuthorizationRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import static org.assertj.core.api.Assertions.assertThat;

class CustomOAuth2AuthorizationRequestResolverTest {

    private ClientRegistrationRepository clientRegistrationRepository;
    private CustomOAuth2AuthorizationRequestResolver resolver;

    @BeforeEach
    void setUp() {
        ClientRegistration google = ClientRegistration.withRegistrationId("google")
                .clientId("client-id")
                .clientSecret("client-secret")
                .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
                .redirectUri("{baseUrl}/login/oauth2/code/{registrationId}")
                .scope("openid", "email", "profile")
                .authorizationUri("https://accounts.google.com/o/oauth2/v2/auth")
                .tokenUri("https://oauth2.googleapis.com/token")
                .userInfoUri("https://openidconnect.googleapis.com/v1/userinfo")
                .userNameAttributeName("sub")
                .clientName("Google")
                .build();
        clientRegistrationRepository = new InMemoryClientRegistrationRepository(google);
        resolver = new CustomOAuth2AuthorizationRequestResolver(clientRegistrationRepository);
    }

    @AfterEach
    void tearDown() {
        RequestContextHolder.resetRequestAttributes();
    }

    @Test
    void returnsNullWhenRequestDoesNotMatchOAuthAuthorizationPath() {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/auth/login");
        request.setServletPath("/api/v1/auth/login");
        request.setParameter("role", "MERCHANT");

        OAuth2AuthorizationRequest result = resolver.resolve(request);

        assertThat(result).isNull();
        assertThat(request.getSession(false)).isNull();
    }

    @Test
    void capturesValidRoleInSessionAndCookieOnResolve() {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/oauth2/authorization/google");
        request.setServletPath("/oauth2/authorization/google");
        request.setParameter("role", "merchant");
        MockHttpServletResponse response = new MockHttpServletResponse();
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request, response));

        OAuth2AuthorizationRequest result = resolver.resolve(request);

        assertThat(result).isNotNull();
        assertThat(request.getSession(false)).isNotNull();
        assertThat(request.getSession(false).getAttribute(CustomOAuth2AuthorizationRequestResolver.ROLE_SESSION_ATTRIBUTE))
                .isEqualTo("ROLE_MERCHANT");

        Cookie roleCookie = response.getCookie(CustomOAuth2AuthorizationRequestResolver.ROLE_COOKIE_NAME);
        assertThat(roleCookie).isNotNull();
        assertThat(roleCookie.getValue()).isEqualTo("ROLE_MERCHANT");
        assertThat(roleCookie.isHttpOnly()).isTrue();
        assertThat(roleCookie.getPath()).isEqualTo("/");
        assertThat(roleCookie.getMaxAge()).isEqualTo(CustomOAuth2AuthorizationRequestResolver.COOKIE_MAX_AGE_SECONDS);
    }

    @Test
    void capturesRoleInSessionWhenRequestContextHasNoResponse() {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/oauth2/authorization/google");
        request.setServletPath("/oauth2/authorization/google");
        request.setParameter("role", "COURIER");
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));

        OAuth2AuthorizationRequest result = resolver.resolve(request);

        assertThat(result).isNotNull();
        assertThat(request.getSession(false).getAttribute(CustomOAuth2AuthorizationRequestResolver.ROLE_SESSION_ATTRIBUTE))
                .isEqualTo("ROLE_COURIER");
    }

    @Test
    void ignoresBlankOrDisallowedRoles() {
        MockHttpServletRequest blankRoleReq = new MockHttpServletRequest("GET", "/oauth2/authorization/google");
        blankRoleReq.setServletPath("/oauth2/authorization/google");
        blankRoleReq.setParameter("role", "   ");
        MockHttpServletResponse blankRoleRes = new MockHttpServletResponse();
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(blankRoleReq, blankRoleRes));

        assertThat(resolver.resolve(blankRoleReq)).isNotNull();
        assertThat(blankRoleReq.getSession(false)).isNull();
        assertThat(blankRoleRes.getCookie(CustomOAuth2AuthorizationRequestResolver.ROLE_COOKIE_NAME)).isNull();

        MockHttpServletRequest adminRoleReq = new MockHttpServletRequest("GET", "/oauth2/authorization/google");
        adminRoleReq.setServletPath("/oauth2/authorization/google");
        adminRoleReq.setParameter("role", "ADMIN");
        MockHttpServletResponse adminRoleRes = new MockHttpServletResponse();
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(adminRoleReq, adminRoleRes));

        assertThat(resolver.resolve(adminRoleReq)).isNotNull();
        assertThat(adminRoleReq.getSession(false)).isNull();
        assertThat(adminRoleRes.getCookie(CustomOAuth2AuthorizationRequestResolver.ROLE_COOKIE_NAME)).isNull();
    }

    @Test
    void resolveWithClientRegistrationIdAndCustomBaseUriCoversBothBranches() {
        CustomOAuth2AuthorizationRequestResolver customBaseResolver =
                new CustomOAuth2AuthorizationRequestResolver(clientRegistrationRepository, "/custom/oauth2");

        MockHttpServletRequest validReq = new MockHttpServletRequest("GET", "/custom/oauth2/google");
        validReq.setServletPath("/custom/oauth2/google");
        validReq.setParameter("role", "customer");
        OAuth2AuthorizationRequest resolved = customBaseResolver.resolve(validReq, "google");
        assertThat(resolved).isNotNull();
        assertThat(validReq.getSession(false).getAttribute(CustomOAuth2AuthorizationRequestResolver.ROLE_SESSION_ATTRIBUTE))
                .isEqualTo("ROLE_CUSTOMER");

        org.springframework.security.oauth2.client.web.DefaultOAuth2AuthorizationRequestResolver mockDefaultResolver =
                org.mockito.Mockito.mock(org.springframework.security.oauth2.client.web.DefaultOAuth2AuthorizationRequestResolver.class);
        org.springframework.test.util.ReflectionTestUtils.setField(customBaseResolver, "defaultResolver", mockDefaultResolver);

        MockHttpServletRequest nonMatchingReq = new MockHttpServletRequest("GET", "/other/path");
        nonMatchingReq.setParameter("role", "MERCHANT");
        org.mockito.Mockito.when(mockDefaultResolver.resolve(nonMatchingReq, "google")).thenReturn(null);
        assertThat(customBaseResolver.resolve(nonMatchingReq, "google")).isNull();
        assertThat(nonMatchingReq.getSession(false)).isNull();
    }
}

