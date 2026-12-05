package com.swiftdrop.tracking.api;

import com.swiftdrop.tracking.dto.EtaResponse;
import com.swiftdrop.tracking.service.EtaService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/tracking")
@RequiredArgsConstructor
public class TrackingEtaController {

    private final EtaService etaService;

    /** Public (no login): covered by the /api/v1/tracking/** rule in SecurityConfig. */
    @GetMapping("/{trackingNumber}/eta")
    public ResponseEntity<EtaResponse> eta(@PathVariable String trackingNumber) {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(etaService.getByTrackingNumber(trackingNumber));
    }
}
