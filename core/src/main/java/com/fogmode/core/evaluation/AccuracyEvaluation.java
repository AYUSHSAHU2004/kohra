package com.fogmode.core.evaluation;

import com.fogmode.core.Stop;
import com.fogmode.core.Timetable;
import com.fogmode.core.TimetableLoader;
import com.fogmode.core.Train;
import com.fogmode.core.Trip;
import com.fogmode.core.alerts.Alert;
import com.fogmode.core.alerts.AlertContext;
import com.fogmode.core.alerts.AlertPolicy;
import com.fogmode.core.alerts.AlertStatus;
import com.fogmode.core.alerts.AlertType;
import com.fogmode.core.alerts.BackupRecommendation;
import com.fogmode.core.predictor.Confidence;
import com.fogmode.core.predictor.DelayHistory;
import com.fogmode.core.predictor.Predictor;
import com.fogmode.core.predictor.RiskResult;
import com.fogmode.core.readings.DataQuality;
import com.fogmode.core.readings.Reading;
import com.fogmode.core.simulator.FogForecastEstimator;
import com.fogmode.core.simulator.FogLevel;
import com.fogmode.core.simulator.MockProvider;
import com.fogmode.core.simulator.Simulator;
import com.fogmode.core.simulator.TruthRun;

import java.time.Duration;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

/** Runs the held-out accuracy evaluation and writes deterministic report files. */
public final class AccuracyEvaluation {
    public static final int FIRST_TEST_SEED = 100_001;
    public static final int JOURNEY_COUNT = 1_000;
    public static final int FIRST_TRAINING_SEED = 1;
    public static final int LAST_TRAINING_SEED = 2_000;
    public static final int CALIBRATION_BIN_COUNT = 10;

    private static final List<Double> FOG_LEVELS = List.of(0.0, 0.1, 0.2, 0.3, 0.4,
            0.5, 0.6, 0.7, 0.8, 0.9);
    private static final List<Double> GAP_LEVELS = List.of(0.0, 0.2, 0.4, 0.6, 0.8, 1.0);
    private static final long FORECAST_SEED_BASE = 7_000_000L;
    private static final long PREDICTION_SEED_BASE = 9_000_000L;
    private static final double MAX_CALIBRATION_ERROR = 0.15;
    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ISO_OFFSET_DATE_TIME;

    private final Timetable timetable;
    private final Trip trip;
    private final Simulator simulator;
    private final Predictor predictor;
    private final AlertPolicy alertPolicy;

    public AccuracyEvaluation() {
        timetable = new TimetableLoader().load();
        trip = demoTrip(timetable);
        simulator = new Simulator(timetable);
        predictor = new Predictor(timetable, DelayHistory.loadDefault());
        alertPolicy = new AlertPolicy();
    }

    public EvaluationReport evaluate() {
        double trainingMissRate = trainingMissRate();
        List<JourneyResult> journeys = new ArrayList<>(JOURNEY_COUNT);
        OffsetDateTime scheduledArrival = scheduledJunctionTime(trip.firstLegTrain(), true);
        OffsetDateTime scheduledSecondDeparture = scheduledJunctionTime(trip.secondLegTrain(), false);
        double baselineDelayThreshold = Duration.between(scheduledArrival, scheduledSecondDeparture)
                .toMinutes() - trip.platformChangeUsualMinutes();
        Set<String> requestedTrains = Set.of(trip.firstLegTrain().number(), trip.secondLegTrain().number());

        for (int index = 0; index < JOURNEY_COUNT; index++) {
            TestCase testCase = testCaseAt(index);
            FogLevel fog = new FogLevel(testCase.fogLevel());
            TruthRun truth = simulator.simulate(trip, fog, testCase.testSeed());
            MockProvider provider = new MockProvider(truth, new DataQuality(testCase.gapLevel()));
            OffsetDateTime predictionAt = scheduledArrival.minusMinutes(60);
            double forecast = FogForecastEstimator.noisyForecast(fog, FORECAST_SEED_BASE + index);
            RiskResult risk = predictor.predict(trip, provider, predictionAt, forecast,
                    PREDICTION_SEED_BASE + index);

            List<Reading> visible = provider.readingsReportedUpTo(predictionAt, requestedTrains);
            Optional<Reading> latestFirstTrainReading = latestUsefulReading(
                    visible, trip.firstLegTrain().number());
            Double lastReportedDelay = latestFirstTrainReading.map(Reading::delayMinutes).orElse(null);
            double delayBaselineRisk = lastReportedDelay != null && lastReportedDelay > baselineDelayThreshold
                    ? 1.0 : 0.0;
            boolean actualMiss = !truth.outcome().madeConnection();
            AlertContext context = new AlertContext("accuracy-" + testCase.testSeed(), 0,
                    trip.secondLegTrain().number(), scheduledSecondDeparture, predictionAt,
                    new BackupRecommendation(Optional.empty(), false));
            var alertDecision = alertPolicy.evaluate(AlertStatus.ON_TRACK, List.of(), risk, context);
            Alert warning = alertDecision.alert()
                    .filter(alert -> alert.type() == AlertType.WARNING || alert.type() == AlertType.URGENT)
                    .orElse(null);
            OffsetDateTime actualSecondDeparture = truth.outcome().legTwoDeparture();
            Long warningLead = warning == null ? null
                    : Duration.between(warning.createdAt(), actualSecondDeparture).toMinutes();
            boolean warnedInAdvance = warningLead != null && warningLead > 0;

            journeys.add(new JourneyResult(testCase.testSeed(), testCase.fogLevel(), testCase.gapLevel(),
                    gapBand(testCase.gapLevel()), predictionAt, risk.missProbability(), risk.confidence(),
                    risk.lastReadingAgeMinutes(), lastReportedDelay, delayBaselineRisk, trainingMissRate,
                    actualMiss, truth.outcome().madeConnection(), actualSecondDeparture,
                    warning == null ? null : warning.type(), warningLead, warnedInAdvance));
        }

        return summarize(journeys, trainingMissRate, baselineDelayThreshold);
    }

    static TestCase testCaseAt(int index) {
        if (index < 0 || index >= JOURNEY_COUNT) {
            throw new IllegalArgumentException("Test case index must be from 0 through " + (JOURNEY_COUNT - 1));
        }
        return new TestCase(FIRST_TEST_SEED + index,
                FOG_LEVELS.get(index % FOG_LEVELS.size()),
                GAP_LEVELS.get((index / FOG_LEVELS.size()) % GAP_LEVELS.size()));
    }

    static int calibrationBin(double probability) {
        if (!Double.isFinite(probability) || probability < 0.0 || probability > 1.0) {
            throw new IllegalArgumentException("Probability must be between 0.0 and 1.0");
        }
        return Math.min(CALIBRATION_BIN_COUNT - 1, (int) (probability * CALIBRATION_BIN_COUNT));
    }

    static String gapBand(double gap) {
        if (gap <= 0.2) {
            return "LOW";
        }
        if (gap <= 0.6) {
            return "MEDIUM";
        }
        return "HIGH";
    }

    private double trainingMissRate() {
        int missed = 0;
        for (int seed = FIRST_TRAINING_SEED; seed <= LAST_TRAINING_SEED; seed++) {
            double fog = FOG_LEVELS.get((seed - FIRST_TRAINING_SEED) % FOG_LEVELS.size());
            TruthRun trainingRun = simulator.simulate(trip, new FogLevel(fog), seed);
            if (!trainingRun.outcome().madeConnection()) {
                missed++;
            }
        }
        return missed / (double) (LAST_TRAINING_SEED - FIRST_TRAINING_SEED + 1);
    }

    private EvaluationReport summarize(
            List<JourneyResult> journeys, double trainingMissRate, double baselineDelayThreshold) {
        List<CalibrationRow> calibration = new ArrayList<>(CALIBRATION_BIN_COUNT);
        for (int bin = 0; bin < CALIBRATION_BIN_COUNT; bin++) {
            int selectedBin = bin;
            List<JourneyResult> members = journeys.stream()
                    .filter(row -> calibrationBin(row.predictedRisk()) == selectedBin).toList();
            calibration.add(new CalibrationRow(bin * 10, (bin + 1) * 10, members.size(),
                    average(members.stream().map(JourneyResult::predictedRisk).toList()),
                    missRate(members)));
        }

        double predictorBrier = brierScore(journeys.stream().map(row ->
                new PredictionOutcome(row.predictedRisk(), row.actualMiss())).toList());
        double delayBaselineBrier = brierScore(journeys.stream().map(row ->
                new PredictionOutcome(row.delayBaselineRisk(), row.actualMiss())).toList());
        double trainingBaselineBrier = brierScore(journeys.stream().map(row ->
                new PredictionOutcome(row.trainingBaselineRisk(), row.actualMiss())).toList());
        List<GapBrierRow> gapScores = List.of("LOW", "MEDIUM", "HIGH").stream().map(band -> {
            List<JourneyResult> members = journeys.stream().filter(row -> row.gapBand().equals(band)).toList();
            return new GapBrierRow(band, members.size(),
                    brierScore(members.stream().map(row ->
                            new PredictionOutcome(row.predictedRisk(), row.actualMiss())).toList()));
        }).toList();

        List<JourneyResult> missed = journeys.stream().filter(JourneyResult::actualMiss).toList();
        List<JourneyResult> missedWarned = missed.stream().filter(JourneyResult::warnedInAdvance).toList();
        List<JourneyResult> warnings = journeys.stream().filter(row -> row.warningType() != null).toList();
        List<Long> warningLeads = warnings.stream().filter(JourneyResult::warnedInAdvance)
                .map(JourneyResult::warningLeadMinutes).toList();
        long falseWarnings = warnings.stream().filter(row -> !row.actualMiss()).count();
        AlertMetrics alertMetrics = new AlertMetrics(missed.size(), missedWarned.size(),
                percent(missedWarned.size(), missed.size()), median(warningLeads), warnings.size(),
                falseWarnings, percent(falseWarnings, warnings.size()));

        boolean brierPass = predictorBrier < delayBaselineBrier && predictorBrier < trainingBaselineBrier;
        List<CalibrationRow> materialCalibrationErrors = calibration.stream()
                .filter(row -> row.count() >= 30)
                .filter(row -> Math.abs(row.averagePredictedRisk() - row.actualMissRate())
                        > MAX_CALIBRATION_ERROR)
                .toList();
        boolean calibrationPass = materialCalibrationErrors.isEmpty();
        return new EvaluationReport(List.copyOf(journeys), calibration, gapScores, alertMetrics,
                predictorBrier, delayBaselineBrier, trainingBaselineBrier, trainingMissRate,
                baselineDelayThreshold, brierPass, calibrationPass, materialCalibrationErrors);
    }

    private static Optional<Reading> latestUsefulReading(List<Reading> readings, String trainNumber) {
        return readings.stream().filter(reading -> reading.trainNumber().equals(trainNumber))
                .max(Comparator.comparing(Reading::observedAt).thenComparingInt(Reading::sequence));
    }

    private OffsetDateTime scheduledJunctionTime(Train train, boolean arrival) {
        Stop junction = train.stops().stream()
                .filter(stop -> stop.stationCode().equals(trip.junctionStationCode()))
                .findFirst().orElseThrow();
        LocalDate originDate = Timetable.originDateForJunction(
                train, trip.junctionStationCode(), trip.junctionDate());
        return Timetable.scheduledAt(train, junction, originDate, !arrival);
    }

    private static double brierScore(List<PredictionOutcome> rows) {
        return rows.stream().mapToDouble(row -> {
            double error = row.prediction() - (row.missed() ? 1.0 : 0.0);
            return error * error;
        }).average().orElse(0.0);
    }

    private static double missRate(List<JourneyResult> rows) {
        return percent((int) rows.stream().filter(JourneyResult::actualMiss).count(), rows.size()) / 100.0;
    }

    private static double average(List<Double> values) {
        return values.stream().mapToDouble(Double::doubleValue).average().orElse(0.0);
    }

    private static double percent(long numerator, long denominator) {
        return denominator == 0 ? 0.0 : numerator * 100.0 / denominator;
    }

    private static Double median(List<Long> values) {
        if (values.isEmpty()) {
            return null;
        }
        List<Long> sorted = values.stream().sorted().toList();
        int middle = sorted.size() / 2;
        if (sorted.size() % 2 == 1) {
            return sorted.get(middle).doubleValue();
        }
        return (sorted.get(middle - 1) + sorted.get(middle)) / 2.0;
    }

    private static Trip demoTrip(Timetable timetable) {
        Train first = timetable.train("12424").orElseThrow();
        Train second = timetable.train("12306").orElseThrow();
        return new Trip(first, "NDLS", "DDU", second, "PNBE", LocalDate.of(2026, 12, 19), 5, 12, 25);
    }

    private static String decimal(double value) {
        return String.format(Locale.ROOT, "%.6f", value);
    }

    private static String jsonString(String value) {
        return "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"")
                .replace("\n", "\\n").replace("\r", "\\r") + "\"";
    }

    public record TestCase(int testSeed, double fogLevel, double gapLevel) {
    }

    public record CalibrationRow(
            int lowerPercent,
            int upperPercent,
            int count,
            double averagePredictedRisk,
            double actualMissRate) {
        public double absoluteCalibrationError() {
            return Math.abs(averagePredictedRisk - actualMissRate);
        }
    }

    public record GapBrierRow(String gapBand, int count, double brierScore) {
    }

    public record AlertMetrics(
            int missedConnections,
            int missedWarnedInAdvance,
            double percentMissedWarnedInAdvance,
            Double medianWarningLeadMinutes,
            int warningCount,
            long falseWarningCount,
            double percentWarningsFalseAlarms) {
    }

    public record JourneyResult(
            int testSeed,
            double fogLevel,
            double gapLevel,
            String gapBand,
            OffsetDateTime predictionAt,
            double predictedRisk,
            Confidence confidence,
            long lastReadingAgeMinutes,
            Double lastReportedDelayMinutes,
            double delayBaselineRisk,
            double trainingBaselineRisk,
            boolean actualMiss,
            boolean madeConnection,
            OffsetDateTime actualSecondTrainDeparture,
            AlertType warningType,
            Long warningLeadMinutes,
            boolean warnedInAdvance) {
    }

    public record EvaluationReport(
            List<JourneyResult> journeys,
            List<CalibrationRow> calibrationRows,
            List<GapBrierRow> gapBrierRows,
            AlertMetrics alertMetrics,
            double predictorBrier,
            double delayBaselineBrier,
            double trainingBaselineBrier,
            double trainingMissRate,
            double delayBaselineThresholdMinutes,
            boolean brierBeatsBothBaselines,
            boolean calibrationWithinThreshold,
            List<CalibrationRow> materialCalibrationErrors) {

        public boolean autoAcceptanceCriteriaMet() {
            return brierBeatsBothBaselines && calibrationWithinThreshold;
        }

        public String toJson() {
            StringBuilder json = new StringBuilder(180_000);
            json.append("{\n  \"method\": {\n")
                    .append("    \"testSeedFirst\": ").append(FIRST_TEST_SEED).append(",\n")
                    .append("    \"testSeedLast\": ").append(FIRST_TEST_SEED + JOURNEY_COUNT - 1).append(",\n")
                    .append("    \"journeyCount\": ").append(journeys.size()).append(",\n")
                    .append("    \"predictionLeadMinutesBeforeScheduledArrival\": 60,\n")
                    .append("    \"fogLevels\": ").append(numberArray(FOG_LEVELS)).append(",\n")
                    .append("    \"dataGapLevels\": ").append(numberArray(GAP_LEVELS)).append(",\n")
                    .append("    \"trainingSeedFirst\": ").append(FIRST_TRAINING_SEED).append(",\n")
                    .append("    \"trainingSeedLast\": ").append(LAST_TRAINING_SEED).append("\n  },\n")
                    .append("  \"scores\": {\n")
                    .append("    \"predictorBrier\": ").append(decimal(predictorBrier)).append(",\n")
                    .append("    \"lastDelayBaselineBrier\": ").append(decimal(delayBaselineBrier)).append(",\n")
                    .append("    \"trainingAverageBaselineBrier\": ").append(decimal(trainingBaselineBrier)).append(",\n")
                    .append("    \"trainingAverageMissRate\": ").append(decimal(trainingMissRate)).append(",\n")
                    .append("    \"lastDelayBaselineThresholdMinutes\": ")
                    .append(decimal(delayBaselineThresholdMinutes)).append(",\n")
                    .append("    \"brierBeatsBothBaselines\": ").append(brierBeatsBothBaselines).append("\n  },\n")
                    .append("  \"calibration\": [\n");
            for (int index = 0; index < calibrationRows.size(); index++) {
                CalibrationRow row = calibrationRows.get(index);
                json.append("    {\"range\": ").append(jsonString(row.lowerPercent() + "-" + row.upperPercent() + "%"))
                        .append(", \"count\": ").append(row.count())
                        .append(", \"averagePredictedRisk\": ").append(decimal(row.averagePredictedRisk()))
                        .append(", \"actualMissRate\": ").append(decimal(row.actualMissRate())).append("}");
                json.append(index + 1 == calibrationRows.size() ? "\n" : ",\n");
            }
            json.append("  ],\n  \"gapBrier\": [\n");
            for (int index = 0; index < gapBrierRows.size(); index++) {
                GapBrierRow row = gapBrierRows.get(index);
                json.append("    {\"gapBand\": ").append(jsonString(row.gapBand()))
                        .append(", \"count\": ").append(row.count())
                        .append(", \"brierScore\": ").append(decimal(row.brierScore())).append("}");
                json.append(index + 1 == gapBrierRows.size() ? "\n" : ",\n");
            }
            json.append("  ],\n  \"alerts\": {\n")
                    .append("    \"missedConnections\": ").append(alertMetrics.missedConnections()).append(",\n")
                    .append("    \"missedWarnedInAdvance\": ").append(alertMetrics.missedWarnedInAdvance()).append(",\n")
                    .append("    \"percentMissedWarnedInAdvance\": ")
                    .append(decimal(alertMetrics.percentMissedWarnedInAdvance())).append(",\n")
                    .append("    \"medianWarningLeadMinutes\": ")
                    .append(nullableNumber(alertMetrics.medianWarningLeadMinutes())).append(",\n")
                    .append("    \"warningCount\": ").append(alertMetrics.warningCount()).append(",\n")
                    .append("    \"falseWarningCount\": ").append(alertMetrics.falseWarningCount()).append(",\n")
                    .append("    \"percentWarningsFalseAlarms\": ")
                    .append(decimal(alertMetrics.percentWarningsFalseAlarms())).append("\n  },\n")
                    .append("  \"acceptance\": {\n")
                    .append("    \"maxCalibrationErrorForGroupsOfAtLeast30\": ")
                    .append(decimal(MAX_CALIBRATION_ERROR)).append(",\n")
                    .append("    \"calibrationWithinThreshold\": ").append(calibrationWithinThreshold).append(",\n")
                    .append("    \"autoAcceptanceCriteriaMet\": ").append(autoAcceptanceCriteriaMet()).append(",\n")
                    .append("    \"calibrationGroupsOverThreshold\": [");
            for (int index = 0; index < materialCalibrationErrors.size(); index++) {
                CalibrationRow row = materialCalibrationErrors.get(index);
                if (index > 0) {
                    json.append(", ");
                }
                json.append(jsonString(row.lowerPercent() + "-" + row.upperPercent() + "%"));
            }
            json.append("]\n  },\n  \"journeys\": [\n");
            for (int index = 0; index < journeys.size(); index++) {
                JourneyResult row = journeys.get(index);
                json.append("    {\"testSeed\": ").append(row.testSeed())
                        .append(", \"fogLevel\": ").append(decimal(row.fogLevel()))
                        .append(", \"dataGapLevel\": ").append(decimal(row.gapLevel()))
                        .append(", \"gapBand\": ").append(jsonString(row.gapBand()))
                        .append(", \"predictionAt\": ").append(jsonString(TIME_FORMAT.format(row.predictionAt())))
                        .append(", \"missProbability\": ").append(decimal(row.predictedRisk()))
                        .append(", \"confidence\": ").append(jsonString(row.confidence().name()))
                        .append(", \"lastReadingAgeMinutes\": ").append(row.lastReadingAgeMinutes())
                        .append(", \"lastReportedDelayMinutes\": ").append(nullableNumber(row.lastReportedDelayMinutes()))
                        .append(", \"lastDelayBaselineRisk\": ").append(decimal(row.delayBaselineRisk()))
                        .append(", \"trainingAverageBaselineRisk\": ").append(decimal(row.trainingBaselineRisk()))
                        .append(", \"actualMiss\": ").append(row.actualMiss())
                        .append(", \"actualSecondTrainDeparture\": ")
                        .append(jsonString(TIME_FORMAT.format(row.actualSecondTrainDeparture())))
                        .append(", \"warningType\": ")
                        .append(row.warningType() == null ? "null" : jsonString(row.warningType().name()))
                        .append(", \"warningLeadMinutes\": ").append(nullableNumber(row.warningLeadMinutes()))
                        .append(", \"warnedInAdvance\": ").append(row.warnedInAdvance()).append("}");
                json.append(index + 1 == journeys.size() ? "\n" : ",\n");
            }
            return json.append("  ]\n}\n").toString();
        }

        public String toMarkdown() {
            StringBuilder markdown = new StringBuilder(12_000);
            markdown.append("# Phase 6 accuracy evaluation\n\n")
                    .append("Accuracy on simulated data only. The delay-history training data and this test set are generated by the same simulator; this is not measured railway accuracy.\n\n")
                    .append("## Repeat this evaluation\n\n```powershell\n.\\mvnw.cmd test\n")
                    .append("java -cp core\\target\\classes com.fogmode.core.evaluation.AccuracyEvaluationCli\n```\n\n")
                    .append("The command uses test seeds ").append(FIRST_TEST_SEED).append("–")
                    .append(FIRST_TEST_SEED + JOURNEY_COUNT - 1)
                    .append(" and never uses them to build training history. The predictor uses the prebuilt history from training seeds 1–2000. Each prediction is made 60 minutes before the first train's scheduled DDU arrival. Alert metrics use the alert decision at that same checkpoint; they do not simulate later alert updates.\n\n")
                    .append("Fog levels are `").append(FOG_LEVELS).append("`; data-gap levels are `")
                    .append(GAP_LEVELS).append("`. LOW gaps are 0.0–0.2, MEDIUM 0.4–0.6, and HIGH 0.8–1.0. The last-delay baseline predicts a miss when the latest useful first-train reading exceeds scheduled connection time minus the usual 12-minute platform change; with no reading it predicts no miss. The training baseline always predicts the average miss rate over training seeds 1–2000, using the same evenly mixed ten fog levels as the history generator.\n\n")
                    .append("## Calibration\n\n| Predicted-risk bin | Mean predicted risk | Actual miss rate | Journeys |\n| --- | ---: | ---: | ---: |\n");
            for (CalibrationRow row : calibrationRows) {
                markdown.append("| ").append(row.lowerPercent()).append("–").append(row.upperPercent())
                        .append("% | ").append(percentFormat(row.averagePredictedRisk()))
                        .append(" | ").append(percentFormat(row.actualMissRate()))
                        .append(" | ").append(row.count()).append(" |\n");
            }
            markdown.append("\n## Brier scores\n\n| Predictor | Last-reported-delay baseline | Training-average baseline | Training average miss rate |\n| ---: | ---: | ---: | ---: |\n| ")
                    .append(decimal(predictorBrier)).append(" | ").append(decimal(delayBaselineBrier))
                    .append(" | ").append(decimal(trainingBaselineBrier)).append(" | ")
                    .append(percentFormat(trainingMissRate)).append(" |\n\n")
                    .append("## Brier score by data-gap level\n\n| Gap level | Journeys | Predictor Brier |\n| --- | ---: | ---: |\n");
            for (GapBrierRow row : gapBrierRows) {
                markdown.append("| ").append(row.gapBand()).append(" | ").append(row.count())
                        .append(" | ").append(decimal(row.brierScore())).append(" |\n");
            }
            List<JourneyResult> missedWithoutAdvanceWarning = journeys.stream()
                    .filter(JourneyResult::actualMiss)
                    .filter(row -> !row.warnedInAdvance())
                    .toList();
            long below25 = missedWithoutAdvanceWarning.stream()
                    .filter(row -> row.predictedRisk() < 0.25).count();
            long from25To40 = missedWithoutAdvanceWarning.stream()
                    .filter(row -> row.predictedRisk() >= 0.25 && row.predictedRisk() < 0.40).count();
            long lowConfidenceHeld = missedWithoutAdvanceWarning.stream()
                    .filter(row -> row.predictedRisk() >= 0.40 && row.confidence() == Confidence.LOW
                            && row.warningType() == null).count();
            long otherAtLeast40 = missedWithoutAdvanceWarning.stream()
                    .filter(row -> row.predictedRisk() >= 0.40)
                    .filter(row -> row.confidence() != Confidence.LOW || row.warningType() != null).count();
            markdown.append("\n## Misses without an advance warning by highest risk shown\n\n")
                    .append("The evaluation records one prediction per journey, at 60 minutes before the scheduled DDU arrival. Therefore ‘highest risk shown’ here is that single checkpoint estimate; later alert updates are not part of this evaluation.\n\n")
                    .append("| Highest risk shown before 12306 departed | Missed journeys without an advance warning |\n")
                    .append("| --- | ---: |\n")
                    .append("| Below 25% | ").append(below25).append(" |\n")
                    .append("| 25% to below 40% | ").append(from25To40).append(" |\n")
                    .append("| 40% or higher, held by the LOW-confidence rule | ")
                    .append(lowConfidenceHeld).append(" |\n")
                    .append("| 40% or higher, not withheld by LOW confidence | ")
                    .append(otherAtLeast40).append(" |\n")
                    .append("| **Total missed without an advance warning** | **")
                    .append(missedWithoutAdvanceWarning.size()).append("** |\n\n");
            markdown.append("\n## Alerts at the prediction checkpoint\n\n| Metric | Result |\n| --- | ---: |\n")
                    .append("| Missed connections | ").append(alertMetrics.missedConnections()).append(" |\n")
                    .append("| Missed connections warned before 12306 departed | ")
                    .append(percentFormat(alertMetrics.percentMissedWarnedInAdvance() / 100.0)).append(" (")
                    .append(alertMetrics.missedWarnedInAdvance()).append("/")
                    .append(alertMetrics.missedConnections()).append(") |\n")
                    .append("| Median advance warning lead time | ")
                    .append(alertMetrics.medianWarningLeadMinutes() == null
                            ? "n/a" : decimal(alertMetrics.medianWarningLeadMinutes()) + " min")
                    .append(" |\n")
                    .append("| Warnings emitted | ").append(alertMetrics.warningCount()).append(" |\n")
                    .append("| Warnings that were false alarms | ")
                    .append(percentFormat(alertMetrics.percentWarningsFalseAlarms() / 100.0)).append(" (")
                    .append(alertMetrics.falseWarningCount()).append("/")
                    .append(alertMetrics.warningCount()).append(") |\n\n")
                    .append("## Interpretation\n\n")
                    .append("Predictor Brier ").append(brierBeatsBothBaselines
                            ? "beats both baselines." : "does not beat both baselines.")
                    .append(" Calibration groups with at least 30 journeys ")
                    .append(calibrationWithinThreshold
                            ? "are all within 15 percentage points." : "include errors above 15 percentage points.")
                    .append("\n\n")
                    .append(autoAcceptanceCriteriaMet()
                            ? "Both prespecified acceptance checks pass; these results meet the user's pre-approval rule."
                            : "At least one prespecified acceptance check fails. No predictor tuning was done; review the tables before deciding whether to accept or improve once.")
                    .append(" Lower alert limits catch more misses but cause more false alarms.")
                    .append("\n");
            return markdown.toString();
        }

        private static String numberArray(List<Double> values) {
            return "[" + values.stream().map(AccuracyEvaluation::decimal)
                    .collect(java.util.stream.Collectors.joining(", ")) + "]";
        }

        private static String nullableNumber(Number number) {
            return number == null ? "null" : decimal(number.doubleValue());
        }

        private static String percentFormat(double fraction) {
            return String.format(Locale.ROOT, "%.1f%%", fraction * 100.0);
        }
    }

    private record PredictionOutcome(double prediction, boolean missed) {
    }
}
