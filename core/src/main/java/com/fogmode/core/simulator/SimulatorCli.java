package com.fogmode.core.simulator;

import com.fogmode.core.Timetable;
import com.fogmode.core.TimetableLoader;
import com.fogmode.core.Train;
import com.fogmode.core.Trip;
import com.fogmode.core.readings.DataQuality;
import com.fogmode.core.readings.Reading;
import com.fogmode.core.readings.ReadingType;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Small local runner for one repeatable journey or the requested 500-seed sweep. */
public final class SimulatorCli {
    private static final DateTimeFormatter TABLE_TIME = DateTimeFormatter.ofPattern("dd HH:mm:ss");

    private SimulatorCli() {
    }

    public static void main(String[] args) {
        Timetable timetable = new TimetableLoader().load();
        Trip trip = demoTrip(timetable);
        Simulator simulator = new Simulator(timetable);
        if (args.length > 0 && args[0].equalsIgnoreCase("--sweep")) {
            printSweep(simulator, trip);
            return;
        }
        if (args.length < 2 || args.length > 3) {
            System.out.println("Usage: SimulatorCli <seed> <fog-level 0.0..1.0> [gap-level 0.0..1.0] | --sweep");
            return;
        }
        long seed = Long.parseLong(args[0]);
        FogLevel fog = new FogLevel(Double.parseDouble(args[1]));
        DataQuality quality = new DataQuality(args.length == 3 ? Double.parseDouble(args[2]) : 0.0);
        printRunWithReadings(simulator.simulate(trip, fog, seed), quality);
    }

    static Trip demoTrip(Timetable timetable) {
        Train first = timetable.train(SimulatorConfig.DEMO_FIRST_TRAIN).orElseThrow();
        Train second = timetable.train(SimulatorConfig.DEMO_SECOND_TRAIN).orElseThrow();
        return new Trip(first, SimulatorConfig.DEMO_BOARDING_STATION, SimulatorConfig.DEMO_JUNCTION_STATION,
                second, SimulatorConfig.DEMO_DESTINATION_STATION, SimulatorConfig.DEMO_JUNCTION_DATE,
                SimulatorConfig.DEMO_TRANSFER_MIN_MINUTES,
                SimulatorConfig.DEMO_TRANSFER_USUAL_MINUTES,
                SimulatorConfig.DEMO_TRANSFER_MAX_MINUTES);
    }

    static void printSweep(Simulator simulator, Trip trip) {
        System.out.println("Fog | Avg DDU arrival delay | 90th percentile | Missed connections");
        for (double level : SimulatorConfig.SWEEP_FOG_LEVELS) {
            List<Double> delays = new ArrayList<>();
            int missed = 0;
            for (int seed = SimulatorConfig.SWEEP_FIRST_SEED;
                    seed < SimulatorConfig.SWEEP_FIRST_SEED + SimulatorConfig.SWEEP_SEED_COUNT; seed++) {
                TruthRun run = simulator.simulate(trip, new FogLevel(level), seed);
                var junction = run.train(trip.firstLegTrain().number()).orElseThrow()
                        .stopAt(trip.junctionStationCode());
                delays.add(minutesBetween(junction.scheduledArrival(), junction.actualArrival()));
                if (!run.outcome().madeConnection()) {
                    missed++;
                }
            }
            delays.sort(Comparator.naturalOrder());
            double average = delays.stream().mapToDouble(Double::doubleValue).average().orElse(0.0);
            double p90 = delays.get((int) Math.ceil(
                    SimulatorConfig.SWEEP_90TH_PERCENTILE * delays.size()) - 1);
            System.out.printf(Locale.ROOT, "%.1f | %.2f min | %.2f min | %.1f%%%n",
                    level, average, p90, 100.0 * missed / SimulatorConfig.SWEEP_SEED_COUNT);
        }
    }

    static void printRunWithReadings(TruthRun run, DataQuality quality) {
        var provider = new MockProvider(run, quality);
        OffsetDateTime latestEvent = run.trains().values().stream()
                .flatMap(train -> train.stops().stream())
                .flatMap(stop -> java.util.stream.Stream.of(stop.actualArrival(), stop.actualDeparture()))
                .filter(java.util.Objects::nonNull)
                .max(Comparator.naturalOrder())
                .orElseThrow();
        OffsetDateTime asOf = latestEvent.plusNanos(Math.round(
                ReadingConfig.MAX_REPORT_DELAY_MINUTES * SimulatorConfig.NANOS_PER_MINUTE));
        List<Reading> readings = provider.readingsReportedUpTo(asOf, run.trains().keySet());
        Map<String, Integer> firstSequenceByObservation = new HashMap<>();
        for (Reading reading : readings) {
            String identity = observationIdentity(reading);
            firstSequenceByObservation.merge(identity, reading.sequence(), Math::min);
        }

        System.out.printf(Locale.ROOT, "Seed %d | fog %.2f | gap %.2f | feed as of %s IST%n",
                run.seed(), run.initialFog().value(), quality.gapLevel(), format(asOf));
        System.out.println("Train | Station | Truth event | Truth delay | Reading observedAt | reportedAt | delay | seq | status");
        int truthEvents = 0;
        int missing = 0;
        int late = (int) readings.stream().filter(reading -> reading.reportedAt().isAfter(reading.observedAt())).count();
        int repeated = (int) readings.stream().filter(reading ->
                reading.sequence() > firstSequenceByObservation.get(observationIdentity(reading))).count();
        for (SimulatedTrain train : run.trains().values()) {
            for (int index = 0; index < train.stops().size(); index++) {
                TruthStop stop = train.stops().get(index);
                EventTimes event = eventTimes(stop);
                truthEvents++;
                List<Reading> atStation = readings.stream()
                        .filter(reading -> reading.trainNumber().equals(train.trainNumber()))
                        .filter(reading -> reading.type() == ReadingType.STATION)
                        .filter(reading -> reading.stationCode().equals(stop.stationCode()))
                        .sorted(Comparator.comparingInt(Reading::sequence))
                        .toList();
                boolean currentUpdateSeen = atStation.stream().anyMatch(reading ->
                        reading.observedAt().equals(event.observedAt()));
                if (!currentUpdateSeen) {
                    missing++;
                }
                if (atStation.isEmpty()) {
                    printReadingRow(train.trainNumber(), stop.stationCode(), event, null, "MISSING");
                } else {
                    for (Reading reading : atStation) {
                        String identity = observationIdentity(reading);
                        boolean isRepeat = reading.sequence() > firstSequenceByObservation.get(identity);
                        boolean isLate = reading.reportedAt().isAfter(reading.observedAt());
                        String status = isRepeat ? (isLate ? "REPEAT + LATE" : "REPEAT")
                                : (isLate ? "LATE" : "CURRENT");
                        if (!currentUpdateSeen) {
                            status += " (current missing)";
                        }
                        printReadingRow(train.trainNumber(), stop.stationCode(), event, reading, status);
                    }
                }
            }
        }
        for (Reading reading : readings.stream().filter(value -> value.type() == ReadingType.CHECKPOINT).toList()) {
            String identity = observationIdentity(reading);
            boolean isRepeat = reading.sequence() > firstSequenceByObservation.get(identity);
            boolean isLate = reading.reportedAt().isAfter(reading.observedAt());
            String status = isRepeat ? (isLate ? "REPEAT + LATE" : "REPEAT")
                    : (isLate ? "LATE" : "CURRENT");
            System.out.printf(Locale.ROOT, "%s | CHECKPOINT %s-%s %.0f%% | - | - | %s | %s | %.1f | %d | %s%n",
                    reading.trainNumber(), reading.sectionFromCode(), reading.sectionToCode(),
                    reading.sectionProgress() * 100.0, format(reading.observedAt()),
                    format(reading.reportedAt()), reading.delayMinutes(), reading.sequence(), status);
        }
        long checkpointCount = readings.stream().filter(reading -> reading.type() == ReadingType.CHECKPOINT).count();
        System.out.printf("Summary: %d truth station events, %d visible readings (%d checkpoints), %d missing current updates, "
                        + "%d late reports, %d repeated old reports.%n",
                truthEvents, readings.size(), checkpointCount, missing, late, repeated);
        ConnectionOutcome outcome = run.outcome();
        System.out.printf(Locale.ROOT, "Connection: %s; platform change %.1f min; margin %+.1f min%n",
                outcome.madeConnection() ? "made" : "missed", outcome.actualPlatformChangeMinutes(), outcome.marginMinutes());
    }

    private static void printReadingRow(
            String trainNumber, String stationCode, EventTimes event, Reading reading, String status) {
        if (reading == null) {
            System.out.printf(Locale.ROOT, "%s | %s | %s | %.1f | - | - | - | - | %s%n",
                    trainNumber, stationCode, format(event.observedAt()), event.delayMinutes(), status);
            return;
        }
        System.out.printf(Locale.ROOT, "%s | %s | %s | %.1f | %s | %s | %.1f | %d | %s%n",
                trainNumber, stationCode, format(event.observedAt()), event.delayMinutes(),
                format(reading.observedAt()), format(reading.reportedAt()), reading.delayMinutes(),
                reading.sequence(), status);
    }

    private static EventTimes eventTimes(TruthStop stop) {
        if (stop.actualArrival() != null) {
            return new EventTimes(stop.actualArrival(), minutesBetween(stop.scheduledArrival(), stop.actualArrival()));
        }
        return new EventTimes(stop.actualDeparture(), minutesBetween(stop.scheduledDeparture(), stop.actualDeparture()));
    }

    private static String observationIdentity(Reading reading) {
        return reading.trainNumber() + "|" + reading.type() + "|" + reading.stationCode() + "|"
                + reading.sectionFromCode() + "|" + reading.sectionToCode() + "|"
                + reading.sectionProgress() + "|" + reading.observedAt() + "|" + reading.delayMinutes();
    }

    private record EventTimes(OffsetDateTime observedAt, double delayMinutes) {
    }

    private static String format(java.time.OffsetDateTime time) {
        return time == null ? "-" : TABLE_TIME.format(time);
    }

    private static double minutesBetween(java.time.OffsetDateTime from, java.time.OffsetDateTime to) {
        return Duration.between(from, to).toNanos() / (double) SimulatorConfig.NANOS_PER_MINUTE;
    }
}
