package com.fogmode.core.simulator;

import com.fogmode.core.DelayBands;
import com.fogmode.core.Stop;
import com.fogmode.core.Timetable;
import com.fogmode.core.TimetableLoader;
import com.fogmode.core.Trip;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Builds the static, simulated delay-history resource from training seeds only. */
public final class DelayHistoryGenerator {
    public static final int FIRST_TRAINING_SEED = 1;
    public static final int LAST_TRAINING_SEED = 2_000;

    private DelayHistoryGenerator() {
    }

    public static void main(String[] args) throws IOException {
        Path output = args.length == 0
                ? Path.of("core", "src", "main", "resources", "history", "section-delay-history.csv")
                : Path.of(args[0]);
        int records = generate(output);
        System.out.printf(Locale.ROOT, "Wrote %d history observations from training seeds %d-%d to %s%n",
                records, FIRST_TRAINING_SEED, LAST_TRAINING_SEED, output);
    }

    public static int generate(Path output) throws IOException {
        Timetable timetable = new TimetableLoader().load();
        Trip trip = SimulatorCli.demoTrip(timetable);
        Simulator simulator = new Simulator(timetable);
        List<String> rows = new ArrayList<>();
        rows.add("kind,timeBand,forecastBand,lengthBand,delayChangeMinutes");

        for (int seed = FIRST_TRAINING_SEED; seed <= LAST_TRAINING_SEED; seed++) {
            // Ten evenly mixed fog levels keep training deterministic and broad.
            FogLevel realFog = new FogLevel(((seed - FIRST_TRAINING_SEED) % 10) / 10.0);
            double forecast = FogForecastEstimator.noisyForecast(realFog, seed * 31L + 17L);
            TruthRun run = simulator.simulate(trip, realFog, seed);
            for (SimulatedTrain train : run.trains().values()) {
                addObservedChanges(rows, train, forecast);
            }
        }

        Files.createDirectories(output.toAbsolutePath().getParent());
        try (BufferedWriter writer = Files.newBufferedWriter(output, StandardCharsets.UTF_8)) {
            for (String row : rows) {
                writer.write(row);
                writer.newLine();
            }
        }
        return rows.size() - 1;
    }

    private static void addObservedChanges(List<String> rows, SimulatedTrain train, double forecast) {
        List<TruthStop> stops = train.stops();
        if (stops.isEmpty()) {
            return;
        }
        TruthStop origin = stops.getFirst();
        if (origin.scheduledDeparture() != null && origin.actualDeparture() != null && stops.size() > 1) {
            double firstSectionMinutes = sectionMinutes(origin, stops.get(1));
            double startDelay = minutesBetween(origin.scheduledDeparture(), origin.actualDeparture());
            addRow(rows, "START", origin.scheduledDeparture().toLocalTime(), forecast,
                    firstSectionMinutes, startDelay);
        }

        for (int index = 1; index < stops.size(); index++) {
            TruthStop previous = stops.get(index - 1);
            TruthStop current = stops.get(index);
            if (previous.scheduledDeparture() == null || previous.actualDeparture() == null
                    || current.scheduledArrival() == null || current.actualArrival() == null) {
                continue;
            }
            double before = minutesBetween(previous.scheduledDeparture(), previous.actualDeparture());
            double after = minutesBetween(current.scheduledArrival(), current.actualArrival());
            addRow(rows, "SECTION", previous.scheduledDeparture().toLocalTime(), forecast,
                    sectionMinutes(previous, current), after - before);
        }
    }

    private static double sectionMinutes(TruthStop from, TruthStop to) {
        return Duration.between(from.scheduledDeparture(), to.scheduledArrival()).toNanos()
                / 60_000_000_000.0;
    }

    private static double minutesBetween(OffsetDateTime scheduled, OffsetDateTime actual) {
        return Duration.between(scheduled, actual).toNanos() / 60_000_000_000.0;
    }

    private static void addRow(
            List<String> rows, String kind, LocalTime sectionStart, double forecast,
            double sectionMinutes, double delayChange) {
        rows.add(String.format(Locale.ROOT, "%s,%s,%s,%s,%.6f", kind,
                DelayBands.time(sectionStart), DelayBands.forecast(forecast),
                DelayBands.sectionLength(sectionMinutes), delayChange));
    }
}
