package com.swiftdrop.merchant.service;

import com.swiftdrop.auth.domain.User;
import com.swiftdrop.auth.repository.UserRepository;
import com.swiftdrop.common.exception.ConflictException;
import com.swiftdrop.common.exception.NotFoundException;
import com.swiftdrop.merchant.domain.Merchant;
import com.swiftdrop.merchant.domain.MerchantStatus;
import com.swiftdrop.merchant.dto.MerchantMapper;
import com.swiftdrop.merchant.dto.MerchantResponseDto;
import com.swiftdrop.merchant.dto.RegisterMerchantRequest;
import com.swiftdrop.merchant.dto.UpdateMerchantProfileRequest;
import com.swiftdrop.merchant.repository.MerchantRepository;
import com.swiftdrop.merchant.security.CurrentMerchantProvider;
import com.swiftdrop.service.AuthService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import com.swiftdrop.common.event.AccountNotifications;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.Authentication;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MerchantServiceTest {

    private enum ProfileField {
        BUSINESS_NAME,
        BUSINESS_TYPE,
        REGISTRATION_NUMBER,
        BUSINESS_ADDRESS,
        BUSINESS_DESCRIPTION,
        CONTACT_NAME,
        CONTACT_PHONE,
        VERIFICATION_DECLARATION
    }

    @Mock
    private UserRepository userRepository;

    @Mock
    private MerchantRepository merchantRepository;

    @Mock
    private AuthService authService;

    @Mock
    private MerchantMapper merchantMapper;

    @Mock
    private CurrentMerchantProvider currentMerchantProvider;

    @Mock
    private Authentication authentication;

    @Mock
    private AccountNotifications accountNotifications;

    @InjectMocks
    private MerchantService merchantService;

    @Test
    @DisplayName("Successfully registers a merchant with MERCHANT user and PENDING status")
    void register_success() {
        RegisterMerchantRequest request = RegisterMerchantRequest.builder()
                .email(" Shop@Example.COM ")
                .password("secret123")
                .businessName("Apex Store")
                .businessType("PRIVATE_LIMITED_COMPANY")
                .registrationNumber("PV12345")
                .businessAddress("12 Main Street, Colombo 03")
                .businessDescription("Retail sale of household goods and gifts.")
                .contactName("John Doe")
                .contactPhone("0712345678")
                .verificationDeclarationAccepted(true)
                .build();

        when(userRepository.findByEmail("shop@example.com")).thenReturn(Optional.empty());
        when(merchantRepository.existsByContactEmail("shop@example.com")).thenReturn(false);
        when(merchantRepository.existsByRegistrationNumber("PV12345")).thenReturn(false);
        User savedUser = new User();
        savedUser.setId(10L);
        savedUser.setEmail("shop@example.com");
        savedUser.setRole("MERCHANT");
        savedUser.setEnabled(true);
        savedUser.setProvider("LOCAL");
        when(authService.createLocalUser(
                "shop@example.com", "secret123", "John Doe", "0712345678", "MERCHANT"))
                .thenReturn(savedUser);

        Merchant savedMerchant = Merchant.builder()
                .id(20L)
                .userId(10L)
                .businessName("Apex Store")
                .businessType("PRIVATE_LIMITED_COMPANY")
                .registrationNumber("PV12345")
                .businessAddress("12 Main Street, Colombo 03")
                .businessDescription("Retail sale of household goods and gifts.")
                .verificationDeclarationAccepted(true)
                .contactName("John Doe")
                .contactEmail("shop@example.com")
                .contactPhone("0712345678")
                .status(MerchantStatus.PENDING)
                .createdAt(Instant.now())
                .build();
        when(merchantRepository.save(any(Merchant.class))).thenReturn(savedMerchant);

        MerchantResponseDto expectedDto = MerchantResponseDto.builder()
                .id(20L)
                .userId(10L)
                .businessName("Apex Store")
                .businessType("PRIVATE_LIMITED_COMPANY")
                .registrationNumber("PV12345")
                .businessAddress("12 Main Street, Colombo 03")
                .businessDescription("Retail sale of household goods and gifts.")
                .verificationDeclarationAccepted(true)
                .contactName("John Doe")
                .contactEmail("shop@example.com")
                .contactPhone("0712345678")
                .status(MerchantStatus.PENDING)
                .createdAt(savedMerchant.getCreatedAt())
                .build();
        when(merchantMapper.toDto(savedMerchant)).thenReturn(expectedDto);

        MerchantResponseDto result = merchantService.register(request);

        assertNotNull(result);
        assertEquals(20L, result.getId());
        assertEquals("shop@example.com", result.getContactEmail());
        assertEquals(MerchantStatus.PENDING, result.getStatus());

        verify(authService).createLocalUser(
                "shop@example.com", "secret123", "John Doe", "0712345678", "MERCHANT");

        // Verify Merchant properties
        ArgumentCaptor<Merchant> merchantCaptor = ArgumentCaptor.forClass(Merchant.class);
        verify(merchantRepository).save(merchantCaptor.capture());
        Merchant capturedMerchant = merchantCaptor.getValue();
        assertEquals(10L, capturedMerchant.getUserId());
        assertEquals("Apex Store", capturedMerchant.getBusinessName());
        assertEquals("PRIVATE_LIMITED_COMPANY", capturedMerchant.getBusinessType());
        assertEquals("PV12345", capturedMerchant.getRegistrationNumber());
        assertEquals("12 Main Street, Colombo 03", capturedMerchant.getBusinessAddress());
        assertEquals("Retail sale of household goods and gifts.", capturedMerchant.getBusinessDescription());
        assertTrue(capturedMerchant.getVerificationDeclarationAccepted());
        assertEquals(MerchantStatus.PENDING, capturedMerchant.getStatus());
    }

    @Test
    @DisplayName("Throws ConflictException when email is already in UserRepository")
    void register_duplicateEmailInUserRepository_throwsConflictException() {
        RegisterMerchantRequest request = RegisterMerchantRequest.builder()
                .email("existing@example.com")
                .password("secret123")
                .businessName("Apex Store")
                .registrationNumber("PV12345")
                .contactName("John Doe")
                .contactPhone("0712345678")
                .build();

        User existing = new User();
        existing.setEmail("existing@example.com");
        when(userRepository.findByEmail("existing@example.com")).thenReturn(Optional.of(existing));

        ConflictException ex = assertThrows(ConflictException.class, () -> merchantService.register(request));
        assertEquals("Email already in use", ex.getMessage());

        verify(userRepository, never()).save(any());
        verifyNoInteractions(authService);
        verify(merchantRepository, never()).save(any());
    }

    @Test
    @DisplayName("Throws ConflictException when contact email exists in MerchantRepository")
    void register_duplicateEmailInMerchantRepository_throwsConflictException() {
        RegisterMerchantRequest request = RegisterMerchantRequest.builder()
                .email("existing@example.com")
                .password("secret123")
                .businessName("Apex Store")
                .registrationNumber("PV12345")
                .contactName("John Doe")
                .contactPhone("0712345678")
                .build();

        when(userRepository.findByEmail("existing@example.com")).thenReturn(Optional.empty());
        when(merchantRepository.existsByContactEmail("existing@example.com")).thenReturn(true);

        ConflictException ex = assertThrows(ConflictException.class, () -> merchantService.register(request));
        assertEquals("Email already in use", ex.getMessage());

        verify(userRepository, never()).save(any());
        verifyNoInteractions(authService);
        verify(merchantRepository, never()).save(any());
    }

    @Test
    @DisplayName("Throws ConflictException when registration number already exists")
    void register_duplicateRegistrationNumber_throwsConflictException() {
        RegisterMerchantRequest request = RegisterMerchantRequest.builder()
                .email("new@example.com")
                .password("secret123")
                .businessName("Apex Store")
                .registrationNumber("PV12345")
                .contactName("John Doe")
                .contactPhone("0712345678")
                .build();

        when(userRepository.findByEmail("new@example.com")).thenReturn(Optional.empty());
        when(merchantRepository.existsByContactEmail("new@example.com")).thenReturn(false);
        when(merchantRepository.existsByRegistrationNumber("PV12345")).thenReturn(true);

        ConflictException ex = assertThrows(ConflictException.class, () -> merchantService.register(request));
        assertEquals("Business registration number already registered", ex.getMessage());

        verify(userRepository, never()).save(any());
        verifyNoInteractions(authService);
        verify(merchantRepository, never()).save(any());
    }

    @Test
    @DisplayName("Resolves logged-in merchant profile via CurrentMerchantProvider")
    void getMyProfile_success() {
        Merchant merchant = Merchant.builder()
                .id(55L)
                .userId(12L)
                .businessName("My Shop")
                .status(MerchantStatus.PENDING)
                .build();
        MerchantResponseDto dto = MerchantResponseDto.builder()
                .id(55L)
                .userId(12L)
                .businessName("My Shop")
                .status(MerchantStatus.PENDING)
                .build();

        when(currentMerchantProvider.getCurrentMerchant(authentication)).thenReturn(merchant);
        when(merchantMapper.toDto(merchant)).thenReturn(dto);

        MerchantResponseDto result = merchantService.getMyProfile(authentication);

        assertNotNull(result);
        assertEquals(55L, result.getId());
        assertEquals("My Shop", result.getBusinessName());
    }

    @Test
    @DisplayName("Updating changed merchant verification details resubmits for review without locking out login")
    void updateMyProfile_changedDetailsResubmitsForReviewAndKeepsLoginEnabled() {
        Merchant merchant = Merchant.builder()
                .id(20L)
                .userId(10L)
                .businessName("Old Store")
                .registrationNumber("OLD-REG-1")
                .contactName("Old Contact")
                .contactEmail("merchant@example.test")
                .contactPhone("0770000000")
                .status(MerchantStatus.APPROVED)
                .reviewedAt(Instant.now())
                .reviewedBy(99L)
                .rejectionReason("old review note")
                .build();
        User user = new User();
        user.setId(10L);
        user.setEnabled(true);
        user.setStatus("ACTIVE");
        UpdateMerchantProfileRequest request = UpdateMerchantProfileRequest.builder()
                .businessName("Ceylon Craft Corner")
                .businessType("SOLE_PROPRIETORSHIP")
                .registrationNumber("BR-M9-2026-01")
                .businessAddress("24 Galle Road, Colombo 03, Sri Lanka")
                .businessDescription("Locally made crafts and gifts for customers across Sri Lanka.")
                .contactName("Alex Morgan")
                .contactPhone("0771234567")
                .verificationDeclarationAccepted(true)
                .build();
        MerchantResponseDto expected = MerchantResponseDto.builder()
                .id(20L)
                .businessName("Ceylon Craft Corner")
                .status(MerchantStatus.PENDING)
                .build();

        when(currentMerchantProvider.getCurrentMerchant(authentication)).thenReturn(merchant);
        when(merchantRepository.existsByRegistrationNumberAndIdNot("BR-M9-2026-01", 20L)).thenReturn(false);
        when(userRepository.findById(10L)).thenReturn(Optional.of(user));
        when(merchantRepository.save(merchant)).thenReturn(merchant);
        when(merchantMapper.toDto(merchant)).thenReturn(expected);

        MerchantResponseDto result = merchantService.updateMyProfile(request, authentication);

        assertEquals(MerchantStatus.PENDING, result.getStatus());
        assertEquals("Ceylon Craft Corner", merchant.getBusinessName());
        assertEquals("BR-M9-2026-01", merchant.getRegistrationNumber());
        assertNull(merchant.getReviewedAt());
        assertNull(merchant.getReviewedBy());
        assertNull(merchant.getRejectionReason());
        assertEquals("ACTIVE", user.getStatus());
        assertTrue(user.isEnabled());
        verify(userRepository).save(user);
        verify(merchantRepository).save(merchant);
    }

    @Test
    @DisplayName("Saving unchanged merchant verification details keeps approval and does not write")
    void updateMyProfile_unchangedDetailsKeepsApproval() {
        Instant reviewedAt = Instant.parse("2026-11-20T10:15:30Z");
        Merchant merchant = Merchant.builder()
                .id(20L)
                .userId(10L)
                .businessName("Ceylon Craft Corner")
                .businessType("SOLE_PROPRIETORSHIP")
                .registrationNumber("BR-M9-2026-01")
                .businessAddress("24 Galle Road, Colombo 03, Sri Lanka")
                .businessDescription("Locally made crafts and gifts for customers across Sri Lanka.")
                .verificationDeclarationAccepted(true)
                .contactName("Alex Morgan")
                .contactEmail("merchant@example.test")
                .contactPhone("0771234567")
                .status(MerchantStatus.APPROVED)
                .reviewedAt(reviewedAt)
                .reviewedBy(99L)
                .build();
        UpdateMerchantProfileRequest request = UpdateMerchantProfileRequest.builder()
                .businessName("Ceylon Craft Corner")
                .businessType("SOLE_PROPRIETORSHIP")
                .registrationNumber("BR-M9-2026-01")
                .businessAddress("24 Galle Road, Colombo 03, Sri Lanka")
                .businessDescription("Locally made crafts and gifts for customers across Sri Lanka.")
                .contactName("Alex Morgan")
                .contactPhone("0771234567")
                .verificationDeclarationAccepted(true)
                .build();
        MerchantResponseDto expected = MerchantResponseDto.builder()
                .id(20L)
                .businessName("Ceylon Craft Corner")
                .status(MerchantStatus.APPROVED)
                .build();

        when(currentMerchantProvider.getCurrentMerchant(authentication)).thenReturn(merchant);
        when(merchantMapper.toDto(merchant)).thenReturn(expected);

        MerchantResponseDto result = merchantService.updateMyProfile(request, authentication);

        assertEquals(MerchantStatus.APPROVED, result.getStatus());
        assertEquals(MerchantStatus.APPROVED, merchant.getStatus());
        assertEquals(reviewedAt, merchant.getReviewedAt());
        assertEquals(99L, merchant.getReviewedBy());
        verify(merchantRepository, never()).existsByRegistrationNumberAndIdNot(anyString(), any());
        verify(merchantRepository, never()).save(any());
        verify(userRepository, never()).findById(any());
        verify(userRepository, never()).save(any());
    }

    @ParameterizedTest
    @EnumSource(ProfileField.class)
    void updateMyProfile_eachVerificationFieldChangeResetsReview(ProfileField changedField) {
        Instant reviewedAt = Instant.parse("2026-11-20T10:15:30Z");
        Merchant merchant = Merchant.builder()
                .id(20L)
                .userId(10L)
                .businessName("Ceylon Craft Corner")
                .businessType("SOLE_PROPRIETORSHIP")
                .registrationNumber("BR-M9-2026-01")
                .businessAddress("24 Galle Road, Colombo 03, Sri Lanka")
                .businessDescription("Locally made crafts and gifts for customers across Sri Lanka.")
                .verificationDeclarationAccepted(true)
                .contactName("Alex Morgan")
                .contactEmail("merchant@example.test")
                .contactPhone("0771234567")
                .status(MerchantStatus.APPROVED)
                .reviewedAt(reviewedAt)
                .reviewedBy(99L)
                .build();
        UpdateMerchantProfileRequest.UpdateMerchantProfileRequestBuilder request = UpdateMerchantProfileRequest.builder()
                .businessName("Ceylon Craft Corner")
                .businessType("SOLE_PROPRIETORSHIP")
                .registrationNumber("BR-M9-2026-01")
                .businessAddress("24 Galle Road, Colombo 03, Sri Lanka")
                .businessDescription("Locally made crafts and gifts for customers across Sri Lanka.")
                .contactName("Alex Morgan")
                .contactPhone("0771234567")
                .verificationDeclarationAccepted(true);
        switch (changedField) {
            case BUSINESS_NAME -> request.businessName("Updated Craft Corner");
            case BUSINESS_TYPE -> request.businessType("PARTNERSHIP");
            case REGISTRATION_NUMBER -> request.registrationNumber("BR-M9-2026-02");
            case BUSINESS_ADDRESS -> request.businessAddress("25 Galle Road, Colombo 03, Sri Lanka");
            case BUSINESS_DESCRIPTION -> request.businessDescription("Updated locally made crafts and gifts.");
            case CONTACT_NAME -> request.contactName("Jordan Morgan");
            case CONTACT_PHONE -> request.contactPhone("0777654321");
            case VERIFICATION_DECLARATION -> request.verificationDeclarationAccepted(false);
        }
        User user = new User();
        user.setId(10L);
        when(currentMerchantProvider.getCurrentMerchant(authentication)).thenReturn(merchant);
        when(merchantRepository.existsByRegistrationNumberAndIdNot(anyString(), eq(20L))).thenReturn(false);
        when(userRepository.findById(10L)).thenReturn(Optional.of(user));
        when(merchantRepository.save(merchant)).thenReturn(merchant);
        when(merchantMapper.toDto(merchant)).thenReturn(MerchantResponseDto.builder()
                .id(20L).status(MerchantStatus.PENDING).build());

        MerchantResponseDto result = merchantService.updateMyProfile(request.build(), authentication);

        assertEquals(MerchantStatus.PENDING, result.getStatus());
        assertNull(merchant.getReviewedAt());
        assertNull(merchant.getReviewedBy());
        assertNull(merchant.getRejectionReason());
        verify(merchantRepository).existsByRegistrationNumberAndIdNot(anyString(), eq(20L));
        verify(userRepository).save(user);
    }

    @Test
    void updateMyProfile_registrationConflictDoesNotChangeMerchant() {
        Merchant merchant = Merchant.builder()
                .id(20L)
                .businessName("Store")
                .businessType("SOLE_PROPRIETORSHIP")
                .registrationNumber("OLD-REG")
                .businessAddress("Old address")
                .businessDescription("Old description")
                .contactName("Old contact")
                .contactPhone("0770000000")
                .verificationDeclarationAccepted(true)
                .status(MerchantStatus.APPROVED)
                .build();
        UpdateMerchantProfileRequest request = UpdateMerchantProfileRequest.builder()
                .businessName("Store")
                .businessType("SOLE_PROPRIETORSHIP")
                .registrationNumber("TAKEN-REG")
                .businessAddress("Old address")
                .businessDescription("Old description")
                .contactName("Old contact")
                .contactPhone("0770000000")
                .verificationDeclarationAccepted(true)
                .build();
        when(currentMerchantProvider.getCurrentMerchant(authentication)).thenReturn(merchant);
        when(merchantRepository.existsByRegistrationNumberAndIdNot("TAKEN-REG", 20L)).thenReturn(true);

        assertThrows(ConflictException.class, () -> merchantService.updateMyProfile(request, authentication));
        assertEquals("OLD-REG", merchant.getRegistrationNumber());
        verify(merchantRepository, never()).save(any());
    }

    @Test
    void updateMyProfile_withoutLinkedUserDoesNotLookUpUser() {
        Merchant merchant = Merchant.builder()
                .id(20L)
                .businessName("Old Store")
                .registrationNumber("OLD-REG")
                .contactName("Old Contact")
                .contactPhone("0770000000")
                .build();
        UpdateMerchantProfileRequest request = UpdateMerchantProfileRequest.builder()
                .businessName("New Store")
                .businessType("SOLE_PROPRIETORSHIP")
                .registrationNumber("NEW-REG")
                .businessAddress("New address")
                .businessDescription("New description")
                .contactName("New Contact")
                .contactPhone("0771234567")
                .verificationDeclarationAccepted(true)
                .build();
        when(currentMerchantProvider.getCurrentMerchant(authentication)).thenReturn(merchant);
        when(merchantRepository.existsByRegistrationNumberAndIdNot("NEW-REG", 20L)).thenReturn(false);
        when(merchantRepository.save(merchant)).thenReturn(merchant);
        when(merchantMapper.toDto(merchant)).thenReturn(MerchantResponseDto.builder()
                .id(20L).status(MerchantStatus.PENDING).build());

        merchantService.updateMyProfile(request, authentication);

        verify(userRepository, never()).findById(any());
        verify(userRepository, never()).save(any());
        verify(merchantRepository).save(merchant);
    }

    @Test
    void updateMyProfile_missingLinkedUserThrowsNotFound() {
        Merchant merchant = Merchant.builder()
                .id(20L)
                .userId(10L)
                .businessName("Old Store")
                .registrationNumber("OLD-REG")
                .contactName("Old Contact")
                .contactPhone("0770000000")
                .build();
        UpdateMerchantProfileRequest request = UpdateMerchantProfileRequest.builder()
                .businessName("New Store")
                .businessType("SOLE_PROPRIETORSHIP")
                .registrationNumber("NEW-REG")
                .businessAddress("New address")
                .businessDescription("New description")
                .contactName("New Contact")
                .contactPhone("0771234567")
                .verificationDeclarationAccepted(true)
                .build();
        when(currentMerchantProvider.getCurrentMerchant(authentication)).thenReturn(merchant);
        when(merchantRepository.existsByRegistrationNumberAndIdNot("NEW-REG", 20L)).thenReturn(false);
        when(userRepository.findById(10L)).thenReturn(Optional.empty());

        assertThrows(NotFoundException.class, () -> merchantService.updateMyProfile(request, authentication));
        verify(merchantRepository, never()).save(any());
    }

    @Test
    void listForAdminUsesAllOrStatusFilteredRepositoryQuery() {
        Merchant merchant = Merchant.builder().id(20L).status(MerchantStatus.PENDING).build();
        var pageable = PageRequest.of(0, 20);
        when(merchantRepository.findAll(pageable)).thenReturn(new PageImpl<>(java.util.List.of(merchant), pageable, 1));
        when(merchantRepository.findByStatus(MerchantStatus.PENDING, pageable))
                .thenReturn(new PageImpl<>(java.util.List.of(merchant), pageable, 1));
        when(merchantMapper.toDto(merchant)).thenReturn(MerchantResponseDto.builder()
                .id(20L).status(MerchantStatus.PENDING).build());

        assertEquals(1, merchantService.listForAdmin(null, pageable).getTotalElements());
        assertEquals(1, merchantService.listForAdmin(MerchantStatus.PENDING, pageable).getTotalElements());

        verify(merchantRepository).findAll(pageable);
        verify(merchantRepository).findByStatus(MerchantStatus.PENDING, pageable);
    }

    @Test
    void reviewWithUnknownAdminThrowsNotFound() {
        Merchant merchant = Merchant.builder().id(55L).status(MerchantStatus.PENDING).build();
        when(merchantRepository.findById(55L)).thenReturn(Optional.of(merchant));
        when(authentication.getName()).thenReturn("missing-admin@example.com");
        when(userRepository.findByEmail("missing-admin@example.com")).thenReturn(Optional.empty());

        assertThrows(NotFoundException.class, () -> merchantService.approve(55L, authentication));
        verify(merchantRepository, never()).save(any());
    }

    @Test
    @DisplayName("Approves a pending merchant and records the admin reviewer")
    void approve_pendingMerchant_success() {
        Merchant merchant = Merchant.builder().id(55L).status(MerchantStatus.PENDING).build();
        User admin = new User();
        admin.setId(7L);
        User merchantUser = new User();
        merchantUser.setId(9L);
        merchantUser.setRole("MERCHANT");
        merchantUser.setStatus("PENDING_APPROVAL");
        merchantUser.setEnabled(false);
        when(merchantRepository.findById(55L)).thenReturn(Optional.of(merchant));
        merchant.setUserId(9L);
        when(authentication.getName()).thenReturn("admin@example.com");
        when(userRepository.findByEmail("admin@example.com")).thenReturn(Optional.of(admin));
        when(userRepository.findById(9L)).thenReturn(Optional.of(merchantUser));
        when(merchantRepository.save(merchant)).thenReturn(merchant);
        when(merchantMapper.toDto(merchant)).thenReturn(MerchantResponseDto.builder()
                .id(55L).status(MerchantStatus.APPROVED).reviewedBy(7L).build());

        MerchantResponseDto result = merchantService.approve(55L, authentication);

        assertEquals(MerchantStatus.APPROVED, merchant.getStatus());
        assertEquals("ACTIVE", merchantUser.getStatus());
        assertTrue(merchantUser.isEnabled());
        verify(userRepository).save(merchantUser);
        assertEquals(7L, merchant.getReviewedBy());
        assertNotNull(merchant.getReviewedAt());
        assertEquals(MerchantStatus.APPROVED, result.getStatus());
    }

    @Test
    @DisplayName("Rejects a pending merchant, records the reason, and keeps user enabled for resubmission")
    void reject_pendingMerchant_success() {
        Merchant merchant = Merchant.builder().id(55L).userId(9L).status(MerchantStatus.PENDING).build();
        User admin = new User();
        admin.setId(7L);
        User merchantUser = new User();
        merchantUser.setId(9L);
        merchantUser.setRole("MERCHANT");
        merchantUser.setStatus("PENDING_APPROVAL");
        merchantUser.setEnabled(false);
        when(merchantRepository.findById(55L)).thenReturn(Optional.of(merchant));
        when(authentication.getName()).thenReturn("admin@example.com");
        when(userRepository.findByEmail("admin@example.com")).thenReturn(Optional.of(admin));
        when(userRepository.findById(9L)).thenReturn(Optional.of(merchantUser));
        when(merchantRepository.save(merchant)).thenReturn(merchant);
        when(merchantMapper.toDto(merchant)).thenReturn(MerchantResponseDto.builder()
                .id(55L).status(MerchantStatus.REJECTED).rejectionReason("Incomplete documents").build());

        MerchantResponseDto result = merchantService.reject(55L, " Incomplete documents ", authentication);

        assertEquals(MerchantStatus.REJECTED, merchant.getStatus());
        assertEquals("Incomplete documents", merchant.getRejectionReason());
        assertEquals("REJECTED", merchantUser.getStatus());
        assertTrue(merchantUser.isEnabled());
        verify(userRepository).save(merchantUser);
        assertEquals(MerchantStatus.REJECTED, result.getStatus());
    }

    @Test
    void approve_nonPendingMerchant_throwsConflict() {
        Merchant merchant = Merchant.builder().id(55L).status(MerchantStatus.APPROVED).build();
        when(merchantRepository.findById(55L)).thenReturn(Optional.of(merchant));

        assertThrows(ConflictException.class, () -> merchantService.approve(55L, authentication));
        verify(merchantRepository, never()).save(any());
    }

    @Test
    void reject_nonPendingMerchant_throwsConflict() {
        Merchant merchant = Merchant.builder().id(55L).status(MerchantStatus.REJECTED).build();
        when(merchantRepository.findById(55L)).thenReturn(Optional.of(merchant));

        assertThrows(ConflictException.class, () -> merchantService.reject(55L, "reason", authentication));
        verify(merchantRepository, never()).save(any());
    }

    @Test
    void approve_unknownMerchant_throwsNotFound() {
        when(merchantRepository.findById(404L)).thenReturn(Optional.empty());

        assertThrows(NotFoundException.class, () -> merchantService.approve(404L, authentication));
    }

    @Test
    void reject_unknownMerchant_throwsNotFound() {
        when(merchantRepository.findById(404L)).thenReturn(Optional.empty());

        assertThrows(NotFoundException.class, () -> merchantService.reject(404L, "reason", authentication));
    }

    @Test
    @DisplayName("approving raises the account event that sends the merchant their approval e-mail")
    void approve_pendingMerchant_raisesApprovedAccountEvent() {
        Merchant merchant = Merchant.builder().id(55L).userId(9L).status(MerchantStatus.PENDING)
                .businessName("Acme Stores").contactEmail("owner@example.com").build();
        User admin = new User();
        admin.setId(7L);
        when(merchantRepository.findById(55L)).thenReturn(Optional.of(merchant));
        when(authentication.getName()).thenReturn("admin@example.com");
        when(userRepository.findByEmail("admin@example.com")).thenReturn(Optional.of(admin));
        when(userRepository.findById(9L)).thenReturn(Optional.of(new User()));
        when(merchantRepository.save(merchant)).thenReturn(merchant);
        when(merchantMapper.toDto(merchant)).thenReturn(MerchantResponseDto.builder().id(55L).build());

        merchantService.approve(55L, authentication);

        // The business name, not the contact person: it is what the merchant calls themselves.
        verify(accountNotifications).approved(9L, "MERCHANT", "Acme Stores", "owner@example.com");
    }

    @Test
    @DisplayName("rejecting passes the trimmed reason on, because the applicant is shown it verbatim")
    void reject_pendingMerchant_raisesRejectedAccountEventWithTheReason() {
        Merchant merchant = Merchant.builder().id(55L).userId(9L).status(MerchantStatus.PENDING)
                .businessName("Acme Stores").contactEmail("owner@example.com").build();
        User admin = new User();
        admin.setId(7L);
        when(merchantRepository.findById(55L)).thenReturn(Optional.of(merchant));
        when(authentication.getName()).thenReturn("admin@example.com");
        when(userRepository.findByEmail("admin@example.com")).thenReturn(Optional.of(admin));
        when(userRepository.findById(9L)).thenReturn(Optional.of(new User()));
        when(merchantRepository.save(merchant)).thenReturn(merchant);
        when(merchantMapper.toDto(merchant)).thenReturn(MerchantResponseDto.builder().id(55L).build());

        merchantService.reject(55L, "  Incomplete documents  ", authentication);

        verify(accountNotifications).rejected(9L, "MERCHANT", "Acme Stores", "owner@example.com",
                "Incomplete documents");
    }
}
