package com.swiftdrop.tracking.api;

import com.swiftdrop.security.AuthenticatedUser;
import com.swiftdrop.tracking.dto.OwnerCourierResponse;
import com.swiftdrop.tracking.service.CourierInfoService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/parcels/{trackingNumber}/courier")
@RequiredArgsConstructor
public class ParcelCourierController {

    private final CourierInfoService courierInfoService;

    /**
     * The courier of one of my parcels, with the phone number while the parcel is active.
     * 204 when there is nothing to show (no courier yet, or cancelled); 404 for someone else's parcel.
     */
    @GetMapping
    @PreAuthorize("hasRole('CUSTOMER')")
    public ResponseEntity<OwnerCourierResponse> get(@PathVariable String trackingNumber,
                                                    @AuthenticationPrincipal AuthenticatedUser currentUser) {
        return courierInfoService.forOwner(currentUser.id(), trackingNumber)
                .map(body -> ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(body))
                .orElseGet(() -> ResponseEntity.noContent().cacheControl(CacheControl.noStore()).build());
    }
}
