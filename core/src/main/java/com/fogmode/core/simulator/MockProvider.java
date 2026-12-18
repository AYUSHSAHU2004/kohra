package com.fogmode.core.simulator;

import com.fogmode.core.readings.DataQuality;
import com.fogmode.core.readings.Reading;
import com.fogmode.core.readings.TrainDataProvider;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/** Converts simulator truth to a fixed, seeded passenger-visible feed. */
public final class MockProvider implements TrainDataProvider {
    private final List<Reading> readings;

    public MockProvider(TruthRun truth, DataQuality quality) {
        Objects.requireNonNull(truth, "truth");
        Objects.requireNonNull(quality, "quality");
        this.readings = makeReadings(truth, quality, truth.seed());
    }

    @Override
    public List<Reading> readingsReportedUpTo(OffsetDateTime simulatedTime, Set<String> trainNumbers) {
        Objects.requireNonNull(simulatedTime, "simulatedTime");
        Objects.requireNonNull(trainNumbers, "trainNumbers");
        Set<String> requested = Set.copyOf(trainNumbers);
        return readings.stream()
                .filter(reading -> requested.contains(reading.trainNumber()))
                .filter(reading -> !reading.reportedAt().isAfter(simulatedTime))
                .sorted(Comparator.comparing(Reading::reportedAt)
                        .thenComparing(Reading::trainNumber)
                        .thenComparingInt(Reading::sequence))
                .toList();
    }

    private static List<Reading> makeReadings(TruthRun truth, DataQuality quality, long seed) {
        List<Reading> generated = new ArrayList<>();
        double gap = quality.gapLevel();
        for (SimulatedTrain train : truth.trains().values()) {
            Reading lastFresh = null;
            for (int index = 0; index < train.stops().size(); index++) {
                TruthStop stop = train.stops().get(index);
                int sequence = index + 1;
                Event event = eventAt(stop);
                String key = train.trainNumber() + "|reading|" + sequence;
                boolean missing = uniform(seed, key + "|missing")
                        < gap * ReadingConfig.MAX_MISSING_PROBABILITY;
                boolean repeatOld = lastFresh != null && !lastFresh.reportedAt().isAfter(event.observedAt())
                        && uniform(seed, key + "|repeat")
                        < gap * ReadingConfig.MAX_OLD_REPEAT_PROBABILITY;

                if (repeatOld) {
                    double lateMinutes = reportingDelayMinutes(seed, key + "|repeat-late", gap);
                    generated.add(new Reading(
                            train.trainNumber(), lastFresh.stationCode(), lastFresh.observedAt(),
                            event.observedAt().plusNanos(nanos(lateMinutes)),
                            lastFresh.delayMinutes(), sequence));
                } else if (!missing) {
                    double delayMinutes = delayMinutes(event);
                    double roundingProbability = Math.min(ReadingConfig.MAX_ROUNDING_PROBABILITY,
                            gap / ReadingConfig.ROUNDING_FULL_GAP_LEVEL);
                    if (uniform(seed, key + "|round") < roundingProbability) {
                        delayMinutes = Math.round(delayMinutes / ReadingConfig.DELAY_ROUNDING_MINUTES)
                                * ReadingConfig.DELAY_ROUNDING_MINUTES;
                    }
                    double lateMinutes = reportingDelayMinutes(seed, key + "|late", gap);
                    Reading reading = new Reading(train.trainNumber(), stop.stationCode(), event.observedAt(),
                            event.observedAt().plusNanos(nanos(lateMinutes)), delayMinutes, sequence);
                    generated.add(reading);
                    lastFresh = reading;
                }
            }
        }
        return List.copyOf(generated);
    }

    private static Event eventAt(TruthStop stop) {
        if (stop.actualArrival() != null) {
            return new Event(stop.scheduledArrival(), stop.actualArrival());
        }
        return new Event(stop.scheduledDeparture(), stop.actualDeparture());
    }

    private static double delayMinutes(Event event) {
        return Math.max(0.0, Duration.between(event.scheduledAt(), event.observedAt()).toNanos()
                / (double) SimulatorConfig.NANOS_PER_MINUTE);
    }

    private static double reportingDelayMinutes(long seed, String key, double gap) {
        if (gap == 0.0) {
            return 0.0;
        }
        double uniform = uniform(seed, key);
        double exponential = -Math.log1p(-uniform) * gap * ReadingConfig.MAX_REPORT_DELAY_MEAN_MINUTES;
        return Math.min(ReadingConfig.MAX_REPORT_DELAY_MINUTES, exponential);
    }

    private static long nanos(double minutes) {
        return Math.max(0L, Math.round(minutes * SimulatorConfig.NANOS_PER_MINUTE));
    }

    private static double uniform(long seed, String key) {
        return new java.util.Random(mix(seed, key)).nextDouble();
    }

    private static long mix(long seed, String key) {
        long hash = seed ^ 0xcbf29ce484222325L;
        for (int index = 0; index < key.length(); index++) {
            hash ^= key.charAt(index);
            hash *= 0x100000001b3L;
        }
        hash ^= hash >>> 33;
        hash *= 0xff51afd7ed558ccdL;
        hash ^= hash >>> 33;
        hash *= 0xc4ceb9fe1a85ec53L;
        return hash ^ (hash >>> 33);
    }

    private record Event(OffsetDateTime scheduledAt, OffsetDateTime observedAt) {
    }
}
