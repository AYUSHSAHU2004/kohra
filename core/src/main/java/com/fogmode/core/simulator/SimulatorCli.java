package com.fogmode.core.simulator;

import com.fogmode.core.Timetable;
import com.fogmode.core.TimetableLoader;
import com.fogmode.core.Train;
import com.fogmode.core.Trip;

import java.time.Duration;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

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
        if (args.length != 2) {
            System.out.println("Usage: SimulatorCli <seed> <fog-level 0.0..1.0> | --sweep");
            return;
        }
        long seed = Long.parseLong(args[0]);
        FogLevel fog = new FogLevel(Double.parseDouble(args[1]));
        printRun(simulator.simulate(trip, fog, seed));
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

    static void printRun(TruthRun run) {
        System.out.printf(Locale.ROOT, "Seed %d | fog %.2f%n", run.seed(), run.initialFog().value());
        System.out.println("Train | Station | Scheduled arrival | Actual arrival | Scheduled departure | Actual departure");
        for (SimulatedTrain train : run.trains().values()) {
            for (TruthStop stop : train.stops()) {
                System.out.printf("%s | %s | %s | %s | %s | %s%n",
                        train.trainNumber(), stop.stationCode(), format(stop.scheduledArrival()),
                        format(stop.actualArrival()), format(stop.scheduledDeparture()),
                        format(stop.actualDeparture()));
            }
        }
        ConnectionOutcome outcome = run.outcome();
        System.out.printf(Locale.ROOT,
                "Connection: %s; platform change %.1f min; margin %+.1f min%n",
                outcome.madeConnection() ? "made" : "missed",
                outcome.actualPlatformChangeMinutes(), outcome.marginMinutes());
        System.out.println("Backup services: " + run.backupTrains().stream()
                .map(train -> train.trainNumber() + " " + train.train().name())
                .toList());
    }

    private static String format(java.time.OffsetDateTime time) {
        return time == null ? "-" : TABLE_TIME.format(time);
    }

    private static double minutesBetween(java.time.OffsetDateTime from, java.time.OffsetDateTime to) {
        return Duration.between(from, to).toNanos() / (double) SimulatorConfig.NANOS_PER_MINUTE;
    }
}
