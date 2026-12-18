package com.fogmode.core.alerts;

import com.fogmode.core.predictor.RiskResult;

import java.time.OffsetDateTime;
import java.util.Objects;

/** Non-random trip and run details needed to construct a pure alert decision. */
public record AlertContext(
        String runId,
        int step,
        String connectionTrainNumber,
        OffsetDateTime scheduledConnectionDeparture,
        OffsetDateTime now,
        BackupRecommendation backup) {
    public AlertContext {
        Objects.requireNonNull(runId, "runId");
        Objects.requireNonNull(connectionTrainNumber, "connectionTrainNumber");
        Objects.requireNonNull(scheduledConnectionDeparture, "scheduledConnectionDeparture");
        Objects.requireNonNull(now, "now");
        Objects.requireNonNull(backup, "backup");
        if (runId.isBlank() || connectionTrainNumber.isBlank()) {
            throw new IllegalArgumentException("Run ID and connection train number must not be blank");
        }
        if (step < 0) {
            throw new IllegalArgumentException("Alert step cannot be negative");
        }
    }
}
