package com.fogmode.core.predictor;

import com.fogmode.core.Stop;
import com.fogmode.core.Timetable;
import com.fogmode.core.TimetableLoader;
import com.fogmode.core.Train;
import com.fogmode.core.Trip;
import com.fogmode.core.readings.Reading;
import com.fogmode.core.simulator.FogForecastEstimator;
import com.fogmode.core.simulator.FogLevel;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PredictorTest {
    private final Timetable timetable = new TimetableLoader().load();
    private final Trip trip = demoTrip();
    private final Predictor predictor = new Predictor(timetable, DelayHistory.loadDefault());
    private final OffsetDateTime now = OffsetDateTime.of(2026, 12, 18, 22, 0, 0, 0,
            ZoneOffset.ofHoursMinutes(5, 30));

    @Test
    void moreFirstTrainDelayRaisesMissRisk() {
        double onTimeRisk = predict(List.of(reading(trip.firstLegTrain(), "NDLS", 0.0)), trip, now, 0.7, 50L)
                .missProbability();
        double lateRisk = predict(List.of(reading(trip.firstLegTrain(), "NDLS", 70.0)), trip, now, 0.7, 50L)
                .missProbability();

        assertTrue(lateRisk > onTimeRisk, onTimeRisk + " -> " + lateRisk);
    }

    @Test
    void longerScheduledConnectionLowersMissRisk() {
        Trip longer = withSecondDeparture(trip, trip.junctionStationCode(), 90);

        double ordinaryRisk = predict(List.of(), trip, now, 0.7, 810L).missProbability();
        double longerRisk = predict(List.of(), longer, now, 0.7, 810L).missProbability();

        assertTrue(longerRisk < ordinaryRisk, ordinaryRisk + " -> " + longerRisk);
    }

    @Test
    void lateSecondTrainLowersMissRisk() {
        double normalRisk = predict(List.of(), trip, now, 0.7, 91L).missProbability();
        double lateSecondRisk = predict(List.of(reading(trip.secondLegTrain(), "NDLS", 75.0)),
                trip, now, 0.7, 91L).missProbability();

        assertTrue(lateSecondRisk < normalRisk, normalRisk + " -> " + lateSecondRisk);
    }

    @Test
    void olderReadingLeavesMoreUnknownSectionsAndWiderArrivalRange() {
        OffsetDateTime evening = OffsetDateTime.of(2026, 12, 18, 23, 30, 0, 0,
                ZoneOffset.ofHoursMinutes(5, 30));
        Reading atOrigin = new Reading("12424", "NDLS",
                OffsetDateTime.of(2026, 12, 18, 16, 20, 0, 0, evening.getOffset()),
                OffsetDateTime.of(2026, 12, 18, 16, 20, 0, 0, evening.getOffset()), 5.0, 1);
        Reading afterTwoSections = new Reading("12424", "PRYJ",
                OffsetDateTime.of(2026, 12, 18, 23, 8, 0, 0, evening.getOffset()),
                OffsetDateTime.of(2026, 12, 18, 23, 8, 0, 0, evening.getOffset()), 5.0, 2);
        RiskResult old = predict(List.of(atOrigin), trip, evening, 0.7, 129L);
        RiskResult fresh = predict(List.of(afterTwoSections), trip, evening, 0.7, 129L);

        assertTrue(rangeMinutes(old) > rangeMinutes(fresh), rangeMinutes(old) + " vs " + rangeMinutes(fresh));
    }

    @Test
    void checkpointReadingIsUsedAsTheTrainCurrentDelay() {
        Train firstTrain = trip.firstLegTrain();
        LocalDate originDate = Timetable.originDateForJunction(
                firstTrain, trip.junctionStationCode(), trip.junctionDate());
        Stop from = firstTrain.stops().get(0);
        Stop to = firstTrain.stops().get(1);
        OffsetDateTime sectionStart = Timetable.scheduledAt(firstTrain, from, originDate, true);
        OffsetDateTime sectionEnd = Timetable.scheduledAt(firstTrain, to, originDate, false);
        OffsetDateTime checkpointTime = sectionStart.plusNanos(
                Duration.between(sectionStart, sectionEnd).toNanos() / 2);
        Reading checkpoint = Reading.checkpoint(firstTrain.number(), checkpointTime, checkpointTime,
                70.0, 2, from.stationCode(), to.stationCode(), 0.5);
        RiskResult fromCheckpoint = predict(List.of(checkpoint), trip, now, 0.7, 129L);

        assertTrue(fromCheckpoint.reason().contains("70 minutes late"));
        assertTrue(fromCheckpoint.leg1ArrivalP10().isBefore(fromCheckpoint.leg1ArrivalP90()));
    }

    @Test
    void sameInputsAndSamplingSeedReturnSameRisk() {
        List<Reading> readings = List.of(reading(trip.firstLegTrain(), "CNB", 17.0));

        assertEquals(predict(readings, trip, now, 0.63, 987L), predict(readings, trip, now, 0.63, 987L));
    }

    @Test
    void whenBothJunctionEventsAreReportedTheResultIsDefinite() {
        OffsetDateTime afterConnection = OffsetDateTime.of(2026, 12, 19, 2, 0, 0, 0,
                ZoneOffset.ofHoursMinutes(5, 30));
        Reading firstAtDdu = new Reading("12424", "DDU", afterConnection.minusMinutes(2),
                afterConnection, 45.0, 4);
        Reading secondAtDdu = new Reading("12306", "DDU", afterConnection.minusMinutes(27),
                afterConnection, 0.0, 4);
        RiskResult result = predict(List.of(firstAtDdu, secondAtDdu), trip, afterConnection, 0.5, 7L);

        assertTrue(result.definite());
        assertEquals(1.0, result.missProbability());
        assertEquals(Confidence.HIGH, result.confidence());
    }

    @Test
    void fiveThousandFuturesFinishUnderOneSecondAfterWarmup() {
        predict(List.of(), trip, now, 0.7, 1L);
        long start = System.nanoTime();
        RiskResult result = predict(List.of(), trip, now, 0.7, 2L);
        long elapsed = System.nanoTime() - start;

        assertEquals(5_000, Predictor.FUTURE_COUNT);
        assertTrue(elapsed < Duration.ofSeconds(1).toNanos(), "Prediction took " + elapsed / 1_000_000 + " ms");
        assertTrue(result.missProbability() >= 0.0 && result.missProbability() <= 1.0);
    }

    @Test
    void historyResourceHasTrainingSamplesForSectionsAndStarts() {
        DelayHistory history = DelayHistory.loadDefault();

        assertTrue(history.sampleCount("SECTION") > 10_000);
        assertTrue(history.sampleCount("START") > 1_000);
    }

    @Test
    void backupCatchChancesAreOrderedAndRepeatableFromTheSameFutures() {
        PredictionAssessment first = predictor.assess(trip, List.of(), now, 0.7, 772L);
        PredictionAssessment again = predictor.assess(trip, List.of(), now, 0.7, 772L);

        assertEquals(first, again);
        assertEquals(List.of("12310", "12394", "12392"), first.backupRisks().stream()
                .map(value -> value.train().number()).toList());
        assertTrue(first.backupRisks().stream().allMatch(value ->
                value.catchProbability() >= 0.0 && value.catchProbability() <= 1.0));
        assertTrue(first.backupRisks().get(0).scheduledDeparture()
                .isBefore(first.backupRisks().get(1).scheduledDeparture()));
    }

    @Test
    void noLaterScheduledBackupProducesAnEmptyBackupList() {
        Trip longWait = withSecondDeparture(trip, 380);
        PredictionAssessment assessment = predictor.assess(longWait, List.of(), now, 0.4, 91L);

        assertTrue(assessment.backupRisks().isEmpty());
    }

    @Test
    void noisyForecastIsSeededAndClippedToZeroThroughOne() {
        double clear = FogForecastEstimator.noisyForecast(new FogLevel(0.0), 19L);
        double dense = FogForecastEstimator.noisyForecast(new FogLevel(1.0), 20L);

        assertEquals(clear, FogForecastEstimator.noisyForecast(new FogLevel(0.0), 19L));
        assertTrue(clear >= 0.0 && clear <= 1.0);
        assertTrue(dense >= 0.0 && dense <= 1.0);
    }

    @Test
    void sparseHistoryGroupFallsBackToWiderTimeAndForecastGroup() throws Exception {
        StringBuilder csv = new StringBuilder("kind,timeBand,forecastBand,lengthBand,delayChangeMinutes\n")
                .append("SECTION,NIGHT,CLEAR,SHORT,1\n");
        for (int sample = 0; sample < 30; sample++) {
            csv.append("SECTION,NIGHT,CLEAR,LONG,7\n");
        }
        DelayHistory sparse = DelayHistory.load(new ByteArrayInputStream(
                csv.toString().getBytes(StandardCharsets.UTF_8)));

        boolean sawWiderGroupSample = false;
        for (int seed = 0; seed < 100; seed++) {
            double sample = sparse.sampleSectionChange(java.time.LocalTime.of(23, 0), 0.1, 30.0,
                    new Random(seed));
            if (sample == 7.0) {
                sawWiderGroupSample = true;
                break;
            }
        }
        assertTrue(sawWiderGroupSample, "sparse exact group should use its wider time+forecast group");
    }

    private RiskResult predict(List<Reading> readings, Trip useTrip, OffsetDateTime at, double forecast, long seed) {
        return predictor.predict(useTrip, readings, at, forecast, seed);
    }

    private Reading reading(Train train, String station, double delay) {
        Stop stop = train.stops().stream().filter(value -> value.stationCode().equals(station))
                .findFirst().orElseThrow();
        LocalDate originDate = Timetable.originDateForJunction(train, "DDU", LocalDate.of(2026, 12, 19));
        OffsetDateTime eventTime = Timetable.scheduledAt(train, stop, originDate, stop.arrival() == null);
        return new Reading(train.number(), station, eventTime, eventTime, delay, 1);
    }

    private static double rangeMinutes(RiskResult result) {
        return Duration.between(result.leg1ArrivalP10(), result.leg1ArrivalP90()).toNanos()
                / 60_000_000_000.0;
    }

    private static Trip withSecondDeparture(Trip original, int addMinutes) {
        return withSecondDeparture(original, original.junctionStationCode(), addMinutes);
    }

    private static Trip withSecondDeparture(Trip original, String junction, int addMinutes) {
        Train old = original.secondLegTrain();
        List<Stop> stops = new ArrayList<>();
        for (Stop stop : old.stops()) {
            if (stop.stationCode().equals(junction)) {
                stops.add(new Stop(stop.stationCode(), stop.arrival(), stop.departure().plusMinutes(addMinutes),
                        stop.dayNumber(), stop.distanceKm()));
            } else if (stop.stationCode().equals(original.destinationStationCode())
                    && stop.arrival() != null && !stop.arrival().isAfter(java.time.LocalTime.of(8, 0))) {
                stops.add(new Stop(stop.stationCode(), stop.arrival().plusMinutes(addMinutes),
                        stop.departure().plusMinutes(addMinutes), stop.dayNumber(), stop.distanceKm()));
            } else {
                stops.add(stop);
            }
        }
        Train changed = new Train(old.number(), old.name(), old.originStationCode(), old.destinationStationCode(),
                old.runningDays(), old.source(), old.checkedOn(), stops);
        return new Trip(original.firstLegTrain(), original.boardingStationCode(), original.junctionStationCode(),
                changed, original.destinationStationCode(), original.junctionDate(),
                original.platformChangeMinMinutes(), original.platformChangeUsualMinutes(),
                original.platformChangeMaxMinutes());
    }

    private static Trip demoTrip() {
        Timetable timetable = new TimetableLoader().load();
        Train first = timetable.train("12424").orElseThrow();
        Train second = timetable.train("12306").orElseThrow();
        return new Trip(first, "NDLS", "DDU", second, "PNBE", LocalDate.of(2026, 12, 19), 5, 12, 25);
    }
}
