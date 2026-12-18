package com.fogmode.core.readings;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.Comparator;
import java.util.OptionalLong;

/** Calculates freshness from the event time, so a repeated old report cannot look fresh. */
public final class ReadingAge {
    private ReadingAge() {
    }

    public static OptionalLong minutesSinceLastUsefulReading(
            Collection<Reading> readings, String trainNumber, OffsetDateTime atTime) {
        return readings.stream()
                .filter(reading -> reading.trainNumber().equals(trainNumber))
                .filter(reading -> !reading.reportedAt().isAfter(atTime))
                .filter(reading -> !reading.observedAt().isAfter(atTime))
                .max(Comparator.comparing(Reading::observedAt))
                .map(reading -> OptionalLong.of(Duration.between(reading.observedAt(), atTime).toMinutes()))
                .orElseGet(OptionalLong::empty);
    }
}
