package com.fogmode.core.predictor;

import com.fogmode.core.Train;

import java.time.OffsetDateTime;
import java.util.Objects;

/** The passenger's simulated chance of reaching a later service in the same Monte Carlo futures. */
public record BackupRisk(
        Train train,
        OffsetDateTime scheduledDeparture,
        OffsetDateTime expectedDeparture,
        double catchProbability) {

    public BackupRisk {
        Objects.requireNonNull(train, "train");
        Objects.requireNonNull(scheduledDeparture, "scheduledDeparture");
        Objects.requireNonNull(expectedDeparture, "expectedDeparture");
        if (!Double.isFinite(catchProbability) || catchProbability < 0.0 || catchProbability > 1.0) {
            throw new IllegalArgumentException("Catch probability must be between 0.0 and 1.0");
        }
    }
}
