package com.swiftdrop.ai.tool;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Component
public class SwiftDropTools {

    private static final Logger log = LoggerFactory.getLogger(SwiftDropTools.class);

    private final RestClient restClient;
    private final String coreApiUrl;

    private static final List<String> VALID_DISTRICTS = List.of(
            "Ampara", "Anuradhapura", "Badulla", "Batticaloa", "Colombo",
            "Galle", "Gampaha", "Hambantota", "Jaffna", "Kalutara",
            "Kandy", "Kegalle", "Kilinochchi", "Kurunegala", "Mannar",
            "Matale", "Matara", "Monaragala", "Mullaitivu", "Nuwara Eliya",
            "Polonnaruwa", "Puttalam", "Ratnapura", "Trincomalee", "Vavuniya"
    );

    public SwiftDropTools(RestClient restClient, @Value("${core-api.base-url}") String coreApiUrl) {
        this.restClient = restClient;
        this.coreApiUrl = coreApiUrl;
    }

    public String getParcelStatus(String trackingNumber) {
        try {
            return restClient.get()
                    .uri(coreApiUrl + "/api/v1/tracking/{trackingNumber}", trackingNumber)
                    .retrieve()
                    .body(String.class);
        } catch (Exception e) {
            log.warn("Failed to retrieve parcel status for tracking number: {}", trackingNumber, e);
            return "NOT_FOUND";
        }
    }

    public String getQuote(String pickupDistrict, String dropoffDistrict, String size, double weightKg) {
        try {
            Map<String, Object> body = new HashMap<>();
            body.put("pickupDistrict", pickupDistrict);
            body.put("dropoffDistrict", dropoffDistrict);
            body.put("weightKg", weightKg);
            body.put("size", size != null ? size : "S");

            return restClient.post()
                    .uri(coreApiUrl + "/api/v1/pricing/quote")
                    .body(body)
                    .retrieve()
                    .body(String.class);
        } catch (Exception e) {
            log.error("Quote API Error for {} to {}", pickupDistrict, dropoffDistrict, e);
            return "ERROR";
        }
    }

    public String resolveDistrict(String city) {
        String cleanCity = city.trim().toLowerCase();

        // Layer 1: Exact District Match
        for (String district : VALID_DISTRICTS) {
            if (district.toLowerCase().equals(cleanCity)) {
                return district;
            }
        }

        // Layer 2: Ask OpenStreetMap Nominatim
        try {
            String url = "https://nominatim.openstreetmap.org/search?q={city},Sri+Lanka&format=json&addressdetails=1&limit=1";
            
            List<Map<String, Object>> response = restClient.get()
                    .uri(url, city)
                    .header("User-Agent", "SwiftDrop-App-Demo")
                    .retrieve()
                    .body(List.class);

            if (response != null && !response.isEmpty()) {
                Map<String, Object> address = (Map<String, Object>) response.get(0).get("address");
                if (address != null) {
                    String rawDistrict = null;
                    if (address.containsKey("state_district")) {
                        rawDistrict = address.get("state_district").toString().replace(" District", "").trim();
                    } else if (address.containsKey("county")) {
                        rawDistrict = address.get("county").toString().replace(" District", "").trim();
                    }

                    if (rawDistrict != null) {
                        for (String valid : VALID_DISTRICTS) {
                            if (valid.equalsIgnoreCase(rawDistrict)) {
                                return valid;
                            }
                        }
                    }
                }
            }
        } catch (Exception e) {
            log.warn("Geocoding failed for: {}. Falling back to fuzzy match.", city);
        }

        // Layer 3: Fuzzy Match (Handles typos like "nuwaraeliya", "awissawella", "colomboo")
        for (String district : VALID_DISTRICTS) {
            String distLower = district.toLowerCase();
            
            // Check if one string contains the other (handles missing spaces)
            if (cleanCity.contains(distLower) || distLower.contains(cleanCity)) {
                return district;
            }

            // Check if first 4 letters match (handles slight typos like "Awissawella" -> "Avissawella")
            if (cleanCity.length() >= 4 && distLower.length() >= 4) {
                if (cleanCity.substring(0, 4).equals(distLower.substring(0, 4))) {
                    return district;
                }
            }
        }

        return city;
    }
}
