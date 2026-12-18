package com.fogmode.core.predictor;

import java.time.OffsetDateTime;

public record RiskResult(
        double missProbability,
        OffsetDateTime leg1ArrivalP10,
        OffsetDateTime leg1ArrivalP50,
        OffsetDateTime leg1ArrivalP90,
        OffsetDateTime expectedLeg2Departure,
        long lastReadingAgeMinutes,
        Confidence confidence,
        String reason,
        boolean definite) {
}
