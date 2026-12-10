package com.swiftdrop.pricing.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.List;

@Data
@Component
@ConfigurationProperties(prefix = "pricing.borders")
public class BorderDistanceConfig {
    /**
     * Thresholds in kilometres. Each entry {maxKm, borders}.
     * A distance ≤ first entry gets that border count, etc.
     * Must be sorted ascending by maxKm.
     */
    private List<Threshold> thresholds = List.of(
            new Threshold(50.0, 1),
            new Threshold(150.0, 2),
            new Threshold(300.0, 3),
            new Threshold(500.0, 4),
            new Threshold(Double.MAX_VALUE, 5)
    );

    @Data
    public static class Threshold {
        private double maxKm;
        private int borders;

        public Threshold() {}
        public Threshold(double maxKm, int borders) {
            this.maxKm = maxKm;
            this.borders = borders;
        }
    }
}
