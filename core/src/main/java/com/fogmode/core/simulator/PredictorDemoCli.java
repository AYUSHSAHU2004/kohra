package com.fogmode.core.simulator;

import com.fogmode.core.Timetable;
import com.fogmode.core.TimetableLoader;
import com.fogmode.core.Trip;
import com.fogmode.core.predictor.DelayHistory;
import com.fogmode.core.predictor.Predictor;
import com.fogmode.core.predictor.RiskResult;
import com.fogmode.core.readings.DataQuality;
import com.fogmode.core.readings.Reading;
import com.fogmode.core.readings.TrainDataProvider;

import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.Set;

/** Demonstrates predictor output while keeping simulator truth outside the predictor package. */
public final class PredictorDemoCli {
    private static final ZoneOffset INDIA_OFFSET = ZoneOffset.ofHoursMinutes(5, 30);
    private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("HH:mm");
    private static final double DEMO_FOG = 0.7;
    private static final double DEMO_GAP = 0.2;

    private PredictorDemoCli() {
    }

    public static void main(String[] args) {
        Timetable timetable = new TimetableLoader().load();
        Trip trip = SimulatorCli.demoTrip(timetable);
        Simulator simulator = new Simulator(timetable);
        Predictor predictor = new Predictor(timetable, DelayHistory.loadDefault());
        OffsetDateTime start = LocalDateTime.of(trip.junctionDate().minusDays(1), java.time.LocalTime.of(21, 0))
                .atOffset(INDIA_OFFSET);
        OffsetDateTime end = start.plusHours(7);
        List<Example> examples = findExamples(simulator, trip, end);
        System.out.printf(Locale.ROOT, "Patchy feed example | fog forecast is noisy | gap %.1f | samples every 30 minutes%n",
                DEMO_GAP);

        for (Example example : examples) {
            System.out.printf("\nTruth label: %s (demo seed %d)%n",
                    example.run().outcome().madeConnection() ? "CONNECTION MADE" : "CONNECTION MISSED",
                    example.seed());
            System.out.println("Time IST | Forecast | Miss risk | Leg 1 arrival P10/P50/P90 | Leg 2 departure | Age | Confidence");
            TrainDataProvider provider = new MockProvider(example.run(), new DataQuality(DEMO_GAP));
            double forecast = FogForecastEstimator.noisyForecast(new FogLevel(DEMO_FOG), example.seed());
            for (OffsetDateTime now = start; !now.isAfter(end); now = now.plusMinutes(30)) {
                RiskResult result = predictor.predict(trip, provider, now, forecast, 91_000L);
                System.out.printf(Locale.ROOT, "%s | %.2f | %5.1f%% | %s/%s/%s | %s | %s | %s%n",
                        now.format(CLOCK), forecast, 100.0 * result.missProbability(),
                        result.leg1ArrivalP10().format(CLOCK), result.leg1ArrivalP50().format(CLOCK),
                        result.leg1ArrivalP90().format(CLOCK), result.expectedLeg2Departure().format(CLOCK),
                        result.lastReadingAgeMinutes() < 0 ? "none" : result.lastReadingAgeMinutes() + "m",
                        result.confidence());
            }
        }
    }

    private static List<Example> findExamples(Simulator simulator, Trip trip, OffsetDateTime asOf) {
        List<Example> examples = new ArrayList<>();
        Set<String> requested = Set.of(trip.firstLegTrain().number(), trip.secondLegTrain().number());
        for (long seed = 3_000L; seed < 50_000L && examples.size() < 2; seed++) {
            TruthRun run = simulator.simulate(trip, new FogLevel(DEMO_FOG), seed);
            if (examples.stream().anyMatch(example -> example.run().outcome().madeConnection()
                    == run.outcome().madeConnection())) {
                continue;
            }
            TrainDataProvider provider = new MockProvider(run, new DataQuality(DEMO_GAP));
            List<Reading> readings = provider.readingsReportedUpTo(asOf, requested);
            Reading firstAtJunction = junctionReading(readings, trip.firstLegTrain().number(), trip.junctionStationCode());
            Reading secondAtJunction = junctionReading(readings, trip.secondLegTrain().number(), trip.junctionStationCode());
            if (firstAtJunction == null || secondAtJunction == null) {
                continue;
            }
            OffsetDateTime firstArrival = Timetable.scheduledAt(trip.firstLegTrain(),
                    trip.firstLegTrain().stops().stream()
                            .filter(stop -> stop.stationCode().equals(trip.junctionStationCode())).findFirst().orElseThrow(),
                    Timetable.originDateForJunction(trip.firstLegTrain(), trip.junctionStationCode(), trip.junctionDate()), false)
                    .plusNanos(Math.round(firstAtJunction.delayMinutes() * 60_000_000_000.0));
            OffsetDateTime secondDeparture = Timetable.scheduledAt(trip.secondLegTrain(),
                    trip.secondLegTrain().stops().stream()
                            .filter(stop -> stop.stationCode().equals(trip.junctionStationCode())).findFirst().orElseThrow(),
                    Timetable.originDateForJunction(trip.secondLegTrain(), trip.junctionStationCode(), trip.junctionDate()), true)
                    .plusNanos(Math.round(secondAtJunction.delayMinutes() * 60_000_000_000.0));
            boolean feedSaysMade = !firstArrival.plusMinutes(trip.platformChangeUsualMinutes()).isAfter(secondDeparture);
            if (feedSaysMade == run.outcome().madeConnection()) {
                examples.add(new Example(seed, run));
            }
        }
        if (examples.size() != 2) {
            throw new IllegalStateException("Could not find both made and missed demo journeys");
        }
        examples.sort((first, second) -> Boolean.compare(
                first.run().outcome().madeConnection(), second.run().outcome().madeConnection()));
        return List.copyOf(examples);
    }

    private static Reading junctionReading(List<Reading> readings, String train, String junction) {
        return readings.stream().filter(reading -> reading.trainNumber().equals(train))
                .filter(reading -> reading.stationCode().equals(junction))
                .max(java.util.Comparator.comparing(Reading::observedAt).thenComparingInt(Reading::sequence))
                .orElse(null);
    }

    private record Example(long seed, TruthRun run) {
    }
}
