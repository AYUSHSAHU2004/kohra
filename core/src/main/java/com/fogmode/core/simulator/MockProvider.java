package com.fogmode.core.simulator;

import com.fogmode.core.readings.DataQuality;
import com.fogmode.core.readings.Reading;
import com.fogmode.core.readings.ReadingType;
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
    public static final int CHECKPOINT_SPACING_KM = 50;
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
            List<PointEvent> events = pointEvents(train);
            for (int eventIndex = 0; eventIndex < events.size(); eventIndex++) {
                PointEvent event = events.get(eventIndex);
                int sequence = eventIndex + 1;
                String key = train.trainNumber() + "|reading|" + sequence;
                boolean missing = uniform(seed, key + "|missing")
                        < gap * ReadingConfig.MAX_MISSING_PROBABILITY;
                boolean repeatOld = lastFresh != null && !lastFresh.reportedAt().isAfter(event.observedAt())
                        && uniform(seed, key + "|repeat")
                        < gap * ReadingConfig.MAX_OLD_REPEAT_PROBABILITY;

                if (repeatOld) {
                    double lateMinutes = reportingDelayMinutes(seed, key + "|repeat-late", gap);
                    generated.add(lastFresh.repeatedAt(sequence,
                            event.observedAt().plusNanos(nanos(lateMinutes))));
                } else if (!missing) {
                    double delayMinutes = delayMinutes(event.scheduledAt(), event.observedAt());
                    double roundingProbability = Math.min(ReadingConfig.MAX_ROUNDING_PROBABILITY,
                            gap / ReadingConfig.ROUNDING_FULL_GAP_LEVEL);
                    if (uniform(seed, key + "|round") < roundingProbability) {
                        delayMinutes = Math.round(delayMinutes / ReadingConfig.DELAY_ROUNDING_MINUTES)
                                * ReadingConfig.DELAY_ROUNDING_MINUTES;
                    }
                    double lateMinutes = reportingDelayMinutes(seed, key + "|late", gap);
                    OffsetDateTime reportedAt = event.observedAt().plusNanos(nanos(lateMinutes));
                    Reading reading = event.type() == ReadingType.CHECKPOINT
                            ? Reading.checkpoint(train.trainNumber(), event.observedAt(), reportedAt,
                            delayMinutes, sequence, event.sectionFromCode(), event.sectionToCode(), event.sectionProgress())
                            : new Reading(train.trainNumber(), event.stationCode(), event.observedAt(),
                            reportedAt, delayMinutes, sequence);
                    generated.add(reading);
                    lastFresh = reading;
                }
            }
        }
        return List.copyOf(generated);
    }

    private static List<PointEvent> pointEvents(SimulatedTrain train) {
        List<PointEvent> events = new ArrayList<>();
        List<TruthStop> stops = train.stops();
        for (TruthStop stop : stops) {
            if (stop.actualArrival() != null) {
                events.add(new PointEvent(stop.stationCode(), stop.scheduledArrival(), stop.actualArrival(),
                        ReadingType.STATION, null, null, 0.0));
            } else if (stop.actualDeparture() != null) {
                events.add(new PointEvent(stop.stationCode(), stop.scheduledDeparture(), stop.actualDeparture(),
                        ReadingType.STATION, null, null, 0.0));
            }
        }
        for (int index = 0; index + 1 < stops.size(); index++) {
            TruthStop from = stops.get(index);
            TruthStop to = stops.get(index + 1);
            if (from.scheduledDeparture() == null || from.actualDeparture() == null
                    || to.scheduledArrival() == null || to.actualArrival() == null) {
                continue;
            }
            int sectionKm = to.distanceKm() - from.distanceKm();
            if (sectionKm <= 1) {
                continue;
            }
            int checkpointKm = ((from.distanceKm() / CHECKPOINT_SPACING_KM) + 1) * CHECKPOINT_SPACING_KM;
            for (; checkpointKm < to.distanceKm(); checkpointKm += CHECKPOINT_SPACING_KM) {
                double progress = (checkpointKm - from.distanceKm()) / (double) sectionKm;
                OffsetDateTime scheduledAt = interpolate(from.scheduledDeparture(), to.scheduledArrival(), progress);
                OffsetDateTime observedAt = interpolate(from.actualDeparture(), to.actualArrival(), progress);
                events.add(new PointEvent("CHECKPOINT", scheduledAt, observedAt, ReadingType.CHECKPOINT,
                        from.stationCode(), to.stationCode(), progress));
            }
        }
        events.sort(Comparator.comparing(PointEvent::observedAt)
                .thenComparing(event -> event.type() == ReadingType.STATION ? 0 : 1));
        return List.copyOf(events);
    }

    private static OffsetDateTime interpolate(OffsetDateTime start, OffsetDateTime end, double progress) {
        long sectionNanos = Duration.between(start, end).toNanos();
        return start.plusNanos(Math.round(sectionNanos * progress));
    }

    private static double delayMinutes(OffsetDateTime scheduledAt, OffsetDateTime observedAt) {
        return Math.max(0.0, Duration.between(scheduledAt, observedAt).toNanos()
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

    private record PointEvent(
            String stationCode,
            OffsetDateTime scheduledAt,
            OffsetDateTime observedAt,
            ReadingType type,
            String sectionFromCode,
            String sectionToCode,
            double sectionProgress) {
    }
}
