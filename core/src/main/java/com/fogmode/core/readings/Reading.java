package com.fogmode.core.readings;

import java.time.OffsetDateTime;
import java.util.Objects;

/** One update a passenger could have received; it contains no future truth. */
public record Reading(
        String trainNumber,
        String stationCode,
        OffsetDateTime observedAt,
        OffsetDateTime reportedAt,
        double delayMinutes,
        int sequence) {

    public Reading {
        Objects.requireNonNull(trainNumber, "trainNumber");
        Objects.requireNonNull(stationCode, "stationCode");
        Objects.requireNonNull(observedAt, "observedAt");
        Objects.requireNonNull(reportedAt, "reportedAt");
        if (trainNumber.isBlank() || stationCode.isBlank()) {
            throw new IllegalArgumentException("Reading train number and station code must not be blank");
        }
        if (reportedAt.isBefore(observedAt)) {
            throw new IllegalArgumentException("Reading reportedAt must not be before observedAt");
        }
        if (!Double.isFinite(delayMinutes) || delayMinutes < 0.0) {
            throw new IllegalArgumentException("Reading delayMinutes must be finite and non-negative");
        }
        if (sequence < 1) {
            throw new IllegalArgumentException("Reading sequence must be positive");
        }
    }
}
