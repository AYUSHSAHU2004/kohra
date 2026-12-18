package com.fogmode.core.simulator;

import com.fogmode.core.Timetable;
import com.fogmode.core.TimetableLoader;
import com.fogmode.core.Trip;
import com.fogmode.core.alerts.Alert;
import com.fogmode.core.alerts.AlertContext;
import com.fogmode.core.alerts.AlertPolicy;
import com.fogmode.core.alerts.AlertStatus;
import com.fogmode.core.alerts.BackupRecommendation;
import com.fogmode.core.predictor.DelayHistory;
import com.fogmode.core.predictor.PredictionAssessment;
import com.fogmode.core.predictor.Predictor;
import com.fogmode.core.readings.DataQuality;
import com.fogmode.core.readings.TrainDataProvider;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Prints every alert emitted for five repeatable, simulated winter journeys. */
public final class AlertHistoryCli {
    private static final long[] DEMO_SEEDS = {42L, 123L, 511L, 3_000L, 3_005L};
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

        System.out.println("Five demo alert histories | fog 0.7 | patch gap 0.6 | updates every 30 simulated minutes");
        for (long seed : DEMO_SEEDS) {
            var truth = new Simulator(timetable).simulate(trip, new FogLevel(0.7), seed);
            TrainDataProvider provider = new MockProvider(truth, new DataQuality(0.6));
            List<Alert> history = new ArrayList<>();
            AlertStatus status = AlertStatus.ON_TRACK;
            int step = 0;
            OffsetDateTime end = START.plusHours(12);
            for (OffsetDateTime now = START; !now.isAfter(end); now = now.plusMinutes(30), step++) {
                double forecast = FogForecastEstimator.noisyForecast(new FogLevel(0.7), seed * 37L + 5L);
                long predictionSeed = 400_000L + seed * 100L + step;
                PredictionAssessment assessment = predictor.assess(trip, provider, now, forecast, predictionSeed);
                BackupRecommendation backup = BackupRecommendation.choose(assessment.backupRisks());
                OffsetDateTime connectionDeparture = scheduledConnectionDeparture(trip);
                AlertContext context = new AlertContext("demo-" + seed, step,
                        trip.secondLegTrain().number(), connectionDeparture, now, backup);
                var decision = policy.evaluate(status, history, assessment.connectionRisk(), context);
                status = decision.status();
                decision.alert().ifPresent(history::add);
            }

            System.out.printf(Locale.ROOT, "%nSeed %d | simulated outcome: %s%n", seed,
                    truth.outcome().madeConnection() ? "CONNECTED" : "MISSED");
            if (history.isEmpty()) {
                System.out.println("  No alerts sent.");
            } else {
                for (Alert alert : history) {
                    System.out.printf("  %s | %-9s | %s%n", alert.createdAt().format(TIME),
                            alert.type(), alert.message());
                }
            }
        }
    }

    private static OffsetDateTime scheduledConnectionDeparture(Trip trip) {
        var junctionStop = trip.secondLegTrain().stops().stream()
                .filter(stop -> stop.stationCode().equals(trip.junctionStationCode()))
                .findFirst().orElseThrow();
        var originDate = Timetable.originDateForJunction(
                trip.secondLegTrain(), trip.junctionStationCode(), trip.junctionDate());
        return Timetable.scheduledAt(trip.secondLegTrain(), junctionStop, originDate, true);
    }
}
