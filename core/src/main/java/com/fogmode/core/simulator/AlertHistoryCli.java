package com.fogmode.core.simulator;

import com.fogmode.core.Timetable;
import com.fogmode.core.TimetableLoader;
import com.fogmode.core.Trip;
import com.fogmode.core.alerts.Alert;
import com.fogmode.core.alerts.AlertContext;
import com.fogmode.core.alerts.AlertPolicy;
import com.fogmode.core.alerts.AlertStatus;
import com.fogmode.core.alerts.BackupRecommendation;
import com.fogmode.core.predictor.Confidence;
import com.fogmode.core.predictor.DelayHistory;
import com.fogmode.core.predictor.PredictionAssessment;
import com.fogmode.core.predictor.Predictor;
import com.fogmode.core.readings.DataQuality;
import com.fogmode.core.readings.TrainDataProvider;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.Duration;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.LinkedHashMap;
import java.util.Map;

/** Prints alert histories for ten seeds and 10-minute risk timelines for the two reviewed misses. */
public final class AlertHistoryCli {
    private static final long[] DEMO_SEEDS = {42L, 123L, 511L, 3_000L, 3_005L, 117L, 218L, 404L, 505L, 808L};
    private static final long[] TIMELINE_SEEDS = {42L, 3_005L};
    private static final double[] REVIEW_WARNING_THRESHOLDS = {0.60, 0.50, 0.40, 0.30};
    private static final int CHECK_MINUTES = 10;
    private static final OffsetDateTime START = OffsetDateTime.of(2026, 12, 18, 20, 0, 0, 0,
            ZoneOffset.ofHoursMinutes(5, 30));
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("dd HH:mm");

    private AlertHistoryCli() {
    }

    public static void main(String[] args) {
        Timetable timetable = new TimetableLoader().load();
        Trip trip = SimulatorCli.demoTrip(timetable);
        Predictor predictor = new Predictor(timetable, DelayHistory.loadDefault());
        AlertPolicy policy = new AlertPolicy();
        Map<Long, List<RiskSnapshot>> allTimelines = new LinkedHashMap<>();
        Map<Long, SeedOutcome> outcomes = new LinkedHashMap<>();

        System.out.println("Ten demo alert histories | fog 0.7 | patch gap 0.6 | predictor checks every 10 simulated minutes");
        for (long seed : DEMO_SEEDS) {
            var truth = new Simulator(timetable).simulate(trip, new FogLevel(0.7), seed);
            TrainDataProvider provider = new MockProvider(truth, new DataQuality(0.6));
            List<Alert> history = new ArrayList<>();
            List<RiskSnapshot> timeline = new ArrayList<>();
            AlertStatus status = AlertStatus.ON_TRACK;
            int step = 0;
            OffsetDateTime actualSecondDeparture = truth.train(trip.secondLegTrain().number()).orElseThrow()
                    .stopAt(trip.junctionStationCode()).actualDeparture();
            OffsetDateTime end = actualSecondDeparture.plusMinutes(60);
            for (OffsetDateTime now = START; !now.isAfter(end); now = now.plusMinutes(CHECK_MINUTES), step++) {
                double forecast = FogForecastEstimator.noisyForecast(new FogLevel(0.7), seed * 37L + 5L);
                long predictionSeed = 400_000L + seed * 100L + step;
                PredictionAssessment assessment = predictor.assess(trip, provider, now, forecast, predictionSeed);
                var risk = assessment.connectionRisk();
                timeline.add(new RiskSnapshot(now, risk.missProbability(), risk.confidence(),
                        risk.lastReadingAgeMinutes(), risk.usefulReadingCount()));
                BackupRecommendation backup = BackupRecommendation.choose(assessment.backupRisks());
                OffsetDateTime connectionDeparture = scheduledConnectionDeparture(trip);
                AlertContext context = new AlertContext("demo-" + seed, step,
                        trip.secondLegTrain().number(), connectionDeparture, now, backup);
                var decision = policy.evaluate(status, history, risk, context);
                status = decision.status();
                decision.alert().ifPresent(history::add);
            }

            boolean madeConnection = truth.outcome().madeConnection();
            allTimelines.put(seed, List.copyOf(timeline));
            outcomes.put(seed, new SeedOutcome(madeConnection, actualSecondDeparture));
            String advanceWarning = earliestAdvanceWarning(history, actualSecondDeparture)
                    .map(alert -> Duration.between(alert.createdAt(), actualSecondDeparture).toMinutes() + " min")
                    .orElse("none");
            System.out.printf(Locale.ROOT, "%nSeed %d | simulated outcome: %s | 12306 actually left DDU %s | "
                            + "advance warning before leave: %s%n",
                    seed, madeConnection ? "CONNECTED" : "MISSED", actualSecondDeparture.format(TIME), advanceWarning);
            if (history.isEmpty()) {
                System.out.println("  No emails sent.");
            } else {
                for (Alert alert : history) {
                    System.out.printf("  %s | %-9s | %s%n", alert.createdAt().format(TIME),
                            alert.type(), alert.message());
                }
            }
            if (!madeConnection && earliestAdvanceWarning(history, actualSecondDeparture).isEmpty()) {
                history.stream().filter(alert -> alert.type() == com.fogmode.core.alerts.AlertType.WARNING
                                || alert.type() == com.fogmode.core.alerts.AlertType.URGENT)
                        .findFirst().ifPresentOrElse(
                                alert -> System.out.printf("  First warning was %d min after 12306 left.%n",
                                        Duration.between(actualSecondDeparture, alert.createdAt()).toMinutes()),
                                () -> System.out.println("  No warning was emitted before or after 12306 left."));
            }
            if (isTimelineSeed(seed)) {
                printTimeline(seed, timeline, actualSecondDeparture);
            }
        }
        printThresholdTradeoff(trip, allTimelines, outcomes);
    }

    private static boolean isTimelineSeed(long seed) {
        return seed == TIMELINE_SEEDS[0] || seed == TIMELINE_SEEDS[1];
    }

    private static java.util.Optional<Alert> earliestAdvanceWarning(
            List<Alert> history, OffsetDateTime actualDeparture) {
        return history.stream()
                .filter(alert -> alert.type() == com.fogmode.core.alerts.AlertType.WARNING
                        || alert.type() == com.fogmode.core.alerts.AlertType.URGENT)
                .filter(alert -> alert.createdAt().isBefore(actualDeparture))
                .min(java.util.Comparator.comparing(Alert::createdAt));
    }

    private static void printTimeline(long seed, List<RiskSnapshot> snapshots, OffsetDateTime actualDeparture) {
        System.out.printf("  Risk timeline seed %d | actual 12306 leave %s IST%n", seed,
                actualDeparture.format(TIME));
        snapshots.stream().filter(snapshot -> snapshot.risk() >= AlertPolicy.WARNING_THRESHOLD)
                .findFirst().ifPresentOrElse(snapshot -> System.out.printf(Locale.ROOT,
                                "  First estimate at/above warning threshold: %s, %.1f%% risk, %s confidence, reading age %s min.%n",
                                snapshot.time().format(TIME), snapshot.risk() * 100.0, snapshot.confidence(),
                                snapshot.ageMinutes() < 0 ? "none" : Long.toString(snapshot.ageMinutes())),
                        () -> System.out.println("  Risk never reached the 60% warning threshold in this timeline."));
        System.out.println("  Simulated time | Miss risk | Confidence | Last-reading age | Useful readings");
        for (RiskSnapshot snapshot : snapshots) {
            String age = snapshot.ageMinutes() < 0 ? "none" : snapshot.ageMinutes() + " min";
            System.out.printf(Locale.ROOT, "  %s | %6.1f%% | %-6s | %-16s | %d%n",
                    snapshot.time().format(TIME), snapshot.risk() * 100.0, snapshot.confidence(),
                    age, snapshot.usefulReadingCount());
        }
    }

    private static void printThresholdTradeoff(
            Trip trip, Map<Long, List<RiskSnapshot>> timelines, Map<Long, SeedOutcome> outcomes) {
        OffsetDateTime scheduledDeparture = scheduledConnectionDeparture(trip);
        long missedCount = outcomes.values().stream().filter(outcome -> !outcome.madeConnection()).count();
        long connectedCount = outcomes.size() - missedCount;
        System.out.println("\nWarning-threshold trade-off from the same ten risk timelines (40% is current; other rows are hypothetical)");
        System.out.println("Threshold | Missed warned >=30m early | Missed warned <30m early | Connected runs warned");
        for (double threshold : REVIEW_WARNING_THRESHOLDS) {
            int missedEarly = 0;
            int missedLate = 0;
            int connectedWarned = 0;
            for (Map.Entry<Long, SeedOutcome> entry : outcomes.entrySet()) {
                SeedOutcome outcome = entry.getValue();
                OffsetDateTime firstWarning = firstEligibleWarning(
                        timelines.get(entry.getKey()), threshold, scheduledDeparture);
                if (firstWarning == null || !firstWarning.isBefore(outcome.actualDeparture())) {
                    continue;
                }
                if (outcome.madeConnection()) {
                    connectedWarned++;
                } else if (!firstWarning.isAfter(outcome.actualDeparture().minusMinutes(30))) {
                    missedEarly++;
                } else {
                    missedLate++;
                }
            }
            String thresholdLabel = String.format(Locale.ROOT, "%.0f%%%s", threshold * 100.0,
                    threshold == AlertPolicy.WARNING_THRESHOLD ? " current" : "");
            System.out.printf(Locale.ROOT, "%14s | %2d/%d                  | %2d/%d                   | %2d/%d%n",
                    thresholdLabel, missedEarly, missedCount, missedLate, missedCount,
                    connectedWarned, connectedCount);
        }
    }

    private static OffsetDateTime firstEligibleWarning(
            List<RiskSnapshot> timeline, double threshold, OffsetDateTime scheduledDeparture) {
        return timeline.stream()
                .filter(snapshot -> snapshot.risk() >= threshold)
                .filter(snapshot -> snapshot.confidence() != Confidence.LOW
                        || snapshot.usefulReadingCount() >= 2
                        || Duration.between(snapshot.time(), scheduledDeparture).toMinutes() < 60)
                .map(RiskSnapshot::time)
                .findFirst().orElse(null);
    }

    private static OffsetDateTime scheduledConnectionDeparture(Trip trip) {
        var junctionStop = trip.secondLegTrain().stops().stream()
                .filter(stop -> stop.stationCode().equals(trip.junctionStationCode()))
                .findFirst().orElseThrow();
        var originDate = Timetable.originDateForJunction(
                trip.secondLegTrain(), trip.junctionStationCode(), trip.junctionDate());
        return Timetable.scheduledAt(trip.secondLegTrain(), junctionStop, originDate, true);
    }

    private record RiskSnapshot(
            OffsetDateTime time,
            double risk,
            Confidence confidence,
            long ageMinutes,
            int usefulReadingCount) {
    }

    private record SeedOutcome(boolean madeConnection, OffsetDateTime actualDeparture) {
    }
}
