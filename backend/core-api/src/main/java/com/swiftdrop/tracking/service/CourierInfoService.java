package com.swiftdrop.tracking.service;

import com.swiftdrop.auth.domain.User;
import com.swiftdrop.auth.repository.UserRepository;
import com.swiftdrop.dispatch.domain.CourierProfile;
import com.swiftdrop.dispatch.repository.CourierProfileRepository;
import com.swiftdrop.parcel.domain.Parcel;
import com.swiftdrop.parcel.domain.ParcelStatus;
import com.swiftdrop.parcel.repository.ParcelRepository;
import com.swiftdrop.tracking.dto.CourierPublicInfo;
import com.swiftdrop.tracking.dto.OwnerCourierResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

/**
 * Builds the courier details for the tracking page.
 * Public view: first name + initial, photo, vehicle, masked plate, never a phone number.
 * Owner view: the same plus the full plate and the phone number, only for the customer who owns the parcel.
 */
@Service
@RequiredArgsConstructor
public class CourierInfoService {

    static final String FALLBACK_NAME = "Your courier";

    private final CourierProfileRepository courierProfileRepository;
    private final UserRepository userRepository;
    private final ParcelRepository parcelRepository;

    private record Details(CourierProfile profile, User user) {
    }

    /** Public courier details, or empty when no courier is assigned or the parcel was cancelled. */
    @Transactional(readOnly = true)
    public Optional<CourierPublicInfo> publicInfoFor(Parcel parcel) {
        ParcelStatus status = parcel.getStatus();
        if (status == null || status == ParcelStatus.CANCELLED) {
            return Optional.empty();
        }
        return find(parcel).map(d -> toPublic(d, status));
    }

    /**
     * Courier details for the owner of the parcel, with the phone number while the parcel is active.
     * Another customer's parcel and an unknown number both give NotFoundException (404),
     * so a tracking number cannot be probed.
     */
    @Transactional(readOnly = true)
    public Optional<OwnerCourierResponse> forOwner(Long customerId, String trackingNumber) {
        String normalized = TrackingService.normalizeOrNull(trackingNumber);
        if (normalized == null) {
            throw TrackingService.notFound();
        }
        Parcel parcel = parcelRepository.findByTrackingNumber(normalized)
                .orElseThrow(TrackingService::notFound);
        if (customerId == null || !customerId.equals(parcel.getCustomerId())) {
            throw TrackingService.notFound();
        }
        ParcelStatus status = parcel.getStatus();
        if (status == null || status == ParcelStatus.CANCELLED) {
            return Optional.empty();
        }
        return find(parcel).map(d -> toOwner(d, status));
    }

    private Optional<Details> find(Parcel parcel) {
        if (parcel.getAssignedCourierId() == null) {
            return Optional.empty();
        }
        return courierProfileRepository.findById(parcel.getAssignedCourierId())
                .map(profile -> new Details(profile, userRepository.findById(profile.getUserId()).orElse(null)));
    }

    private CourierPublicInfo toPublic(Details d, ParcelStatus status) {
        String name = displayName(d.user());
        if (CourierVisibility.isFinished(status)) {
            return new CourierPublicInfo(name, null, null, null, null, null, false);
        }
        CourierProfile p = d.profile();
        return new CourierPublicInfo(
                name,
                blankToNull(p.getProfilePhotoUrl()),
                p.getVehicleType(),
                blankToNull(p.getVehicleModel()),
                blankToNull(p.getVehicleColor()),
                maskPlate(p.getVehiclePlateNumber()),
                true);
    }

    private OwnerCourierResponse toOwner(Details d, ParcelStatus status) {
        String name = displayName(d.user());
        if (CourierVisibility.isFinished(status)) {
            return new OwnerCourierResponse(name, null, null, null, null, null, null, false);
        }
        CourierProfile p = d.profile();
        boolean canCall = CourierVisibility.canCall(status);
        String phone = canCall && d.user() != null ? blankToNull(d.user().getPhoneNumber()) : null;
        return new OwnerCourierResponse(
                name,
                blankToNull(p.getProfilePhotoUrl()),
                p.getVehicleType(),
                blankToNull(p.getVehicleModel()),
                blankToNull(p.getVehicleColor()),
                blankToNull(p.getVehiclePlateNumber()),
                phone,
                phone != null);
    }

    /** "Kasun Perera" -> "Kasun P."; "Kasun" -> "Kasun"; unknown -> "Your courier". */
    static String displayName(User user) {
        if (user == null || user.getFullName() == null || user.getFullName().isBlank()) {
            return FALLBACK_NAME;
        }
        String[] parts = user.getFullName().trim().split("\\s+");
        String first = capitalize(parts[0]);
        if (parts.length == 1) {
            return first;
        }
        String last = parts[parts.length - 1];
        String initial = new String(Character.toChars(Character.toUpperCase(last.codePointAt(0))));
        return first + " " + initial + ".";
    }

    /** "kasun" -> "Kasun". Only the first letter changes. */
    private static String capitalize(String word) {
        int first = word.codePointAt(0);
        return new String(Character.toChars(Character.toUpperCase(first))) + word.substring(Character.charCount(first));
    }

    /** Hides the last two letters or digits: "BCD-4821" -> "BCD-48••". Blank -> null. */
    static String maskPlate(String plate) {
        if (plate == null || plate.isBlank()) {
            return null;
        }
        char[] chars = plate.trim().toCharArray();
        int masked = 0;
        for (int i = chars.length - 1; i >= 0 && masked < 2; i--) {
            if (Character.isLetterOrDigit(chars[i])) {
                chars[i] = '\u2022';
                masked++;
            }
        }
        return new String(chars);
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
