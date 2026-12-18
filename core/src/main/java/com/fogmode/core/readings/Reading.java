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
        int sequence,
        ReadingType type,
        String sectionFromCode,
        String sectionToCode,
        double sectionProgress) {

    public Reading(
            String trainNumber,
            String stationCode,
            OffsetDateTime observedAt,
            OffsetDateTime reportedAt,
            double delayMinutes,
            int sequence) {
        this(trainNumber, stationCode, observedAt, reportedAt, delayMinutes, sequence,
                ReadingType.STATION, null, null, 0.0);
    }

    public static Reading checkpoint(
            String trainNumber,
            OffsetDateTime observedAt,
            OffsetDateTime reportedAt,
            double delayMinutes,
            int sequence,
            String sectionFromCode,
            String sectionToCode,
            double sectionProgress) {
        return new Reading(trainNumber, "CHECKPOINT", observedAt, reportedAt, delayMinutes, sequence,
                ReadingType.CHECKPOINT, sectionFromCode, sectionToCode, sectionProgress);
    }

    public Reading repeatedAt(int newSequence, OffsetDateTime newReportedAt) {
        return new Reading(trainNumber, stationCode, observedAt, newReportedAt, delayMinutes, newSequence,
                type, sectionFromCode, sectionToCode, sectionProgress);
    }

    public Reading {
        Objects.requireNonNull(trainNumber, "trainNumber");
        Objects.requireNonNull(stationCode, "stationCode");
        Objects.requireNonNull(observedAt, "observedAt");
        Objects.requireNonNull(reportedAt, "reportedAt");
        Objects.requireNonNull(type, "type");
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
        if (type == ReadingType.STATION && ("CHECKPOINT".equals(stationCode)
                || sectionFromCode != null || sectionToCode != null || sectionProgress != 0.0)) {
            throw new IllegalArgumentException("Station readings cannot carry checkpoint section metadata");
        }
        if (type == ReadingType.CHECKPOINT) {
            if (!"CHECKPOINT".equals(stationCode)) {
                throw new IllegalArgumentException("Checkpoint readings must use the CHECKPOINT label");
            }
            if (sectionFromCode == null || sectionToCode == null || sectionFromCode.isBlank()
                    || sectionToCode.isBlank() || sectionFromCode.equals(sectionToCode)) {
                throw new IllegalArgumentException("Checkpoint readings need two real adjacent station codes");
            }
            if (!Double.isFinite(sectionProgress) || sectionProgress <= 0.0 || sectionProgress >= 1.0) {
                throw new IllegalArgumentException("Checkpoint section progress must be between 0.0 and 1.0");
            }
        }
    }
}
