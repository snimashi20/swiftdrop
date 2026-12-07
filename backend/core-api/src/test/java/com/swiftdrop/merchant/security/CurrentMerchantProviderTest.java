package com.swiftdrop.merchant.security;

import com.swiftdrop.auth.domain.User;
import com.swiftdrop.auth.repository.UserRepository;
import com.swiftdrop.common.exception.ForbiddenException;
import com.swiftdrop.common.exception.NotFoundException;
import com.swiftdrop.merchant.domain.Merchant;
import com.swiftdrop.merchant.repository.MerchantRepository;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.Authentication;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CurrentMerchantProviderTest {
    @Mock UserRepository userRepository;
    @Mock MerchantRepository merchantRepository;
    @Mock Authentication authentication;
    @InjectMocks CurrentMerchantProvider provider;

    @Test
    void missingAuthenticationIsForbidden() {
        assertThrows(ForbiddenException.class, () -> provider.getCurrentMerchant(null));
        when(authentication.getName()).thenReturn(null);
        assertThrows(ForbiddenException.class, () -> provider.getCurrentMerchant(authentication));
    }

    @Test
    void merchantPrincipalResolvesMerchantDirectly() {
        Merchant merchant = Merchant.builder().id(8L).build();
        when(authentication.getName()).thenReturn("api-key-user");
        when(authentication.getPrincipal()).thenReturn(new MerchantPrincipal(8L));
        when(merchantRepository.findById(8L)).thenReturn(Optional.of(merchant));

        assertSame(merchant, provider.getCurrentMerchant(authentication));
        verify(userRepository, never()).findByEmail("api-key-user");
    }

    @Test
    void merchantPrincipalWithoutProfileIsNotFound() {
        when(authentication.getName()).thenReturn("api-key-user");
        when(authentication.getPrincipal()).thenReturn(new MerchantPrincipal(8L));
        when(merchantRepository.findById(8L)).thenReturn(Optional.empty());

        assertThrows(NotFoundException.class, () -> provider.getCurrentMerchant(authentication));
    }

    @Test
    void userAuthenticationResolvesMerchantByUserId() {
        User user = new User();
        user.setId(12L);
        Merchant merchant = Merchant.builder().id(9L).userId(12L).build();
        when(authentication.getName()).thenReturn("merchant@example.com");
        when(authentication.getPrincipal()).thenReturn("merchant@example.com");
        when(userRepository.findByEmail("merchant@example.com")).thenReturn(Optional.of(user));
        when(merchantRepository.findByUserId(12L)).thenReturn(Optional.of(merchant));

        assertSame(merchant, provider.getCurrentMerchant(authentication));
    }

    @Test
    void missingUserOrMerchantProfileIsNotFound() {
        when(authentication.getName()).thenReturn("merchant@example.com");
        when(authentication.getPrincipal()).thenReturn("merchant@example.com");
        when(userRepository.findByEmail("merchant@example.com")).thenReturn(Optional.empty());
        assertThrows(NotFoundException.class, () -> provider.getCurrentMerchant(authentication));

        User user = new User();
        user.setId(12L);
        when(userRepository.findByEmail("merchant@example.com")).thenReturn(Optional.of(user));
        when(merchantRepository.findByUserId(12L)).thenReturn(Optional.empty());
        NotFoundException exception = assertThrows(
                NotFoundException.class, () -> provider.getCurrentMerchant(authentication));
        assertEquals("Merchant profile not found for user", exception.getMessage());
    }
}
