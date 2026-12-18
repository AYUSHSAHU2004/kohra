package com.fogmode.core.simulator;

import com.fogmode.core.Timetable;
import com.fogmode.core.TimetableLoader;
import com.fogmode.core.Trip;
import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SimulatorTest {
    private final Timetable timetable = new TimetableLoader().load();
    private final Simulator simulator = new Simulator(timetable);
    private final Trip trip = SimulatorCli.demoTrip(timetable);

    @Test
    void sameSeedProducesSameTrainTruthAndOutcome() {
        TruthRun first = simulator.simulate(trip, new FogLevel(0.6), 219L);
        TruthRun second = simulator.simulate(trip, new FogLevel(0.6), 219L);

        assertEquals(first.trains(), second.trains());
        assertEquals(first.outcome(), second.outcome());
        assertEquals(List.of("12310", "12394", "12392"),
                first.backupTrains().stream().map(SimulatedTrain::trainNumber).toList());
    }

    @Test
    void simulatedJourneyUsesEachTrainsOriginDateAcrossMidnight() {
        TruthRun run = simulator.simulate(trip, new FogLevel(0.3), 8L);
        TruthStop origin = run.train(trip.firstLegTrain().number()).orElseThrow().stops().getFirst();
        TruthStop junction = run.train(trip.firstLegTrain().number()).orElseThrow()
                .stopAt(trip.junctionStationCode());

        assertEquals(trip.junctionDate().minusDays(1), origin.scheduledDeparture().toLocalDate());
        assertEquals(trip.junctionDate(), junction.actualArrival().toLocalDate());
    }

    @Test
    void defaultDemoTripValidatesWhenBothOriginServicesRun() {
        assertEquals(java.time.LocalDate.of(2026, 12, 19), trip.junctionDate());
        assertEquals(java.time.DayOfWeek.FRIDAY, Timetable.originDateForJunction(
                trip.firstLegTrain(), trip.junctionStationCode(), trip.junctionDate()).getDayOfWeek());
        assertEquals(java.time.DayOfWeek.FRIDAY, Timetable.originDateForJunction(
                trip.secondLegTrain(), trip.junctionStationCode(), trip.junctionDate()).getDayOfWeek());
        assertTrue(timetable.validateTrip(trip).isEmpty());
    }

    @Test
    void fogCurvePeaksBeforeMorningAndIsLowInTheAfternoon() {
        FogLevel fog = new FogLevel(0.8);

        assertTrue(fog.timeOfDaySeverity(java.time.LocalTime.of(6, 0))
                > fog.timeOfDaySeverity(java.time.LocalTime.of(14, 0)));
        assertTrue(fog.timeOfDaySeverity(java.time.LocalTime.of(6, 0))
                > fog.timeOfDaySeverity(java.time.LocalTime.of(22, 0)));
    }

    @Test
    void averageArrivalDelayRisesAtTheRequestedFogLevelsAcrossFiveHundredSeeds() {
        List<Double> levels = List.of(0.0, 0.3, 0.6, 0.9);
        List<Double> averages = new ArrayList<>();
        for (double level : levels) {
            double total = 0.0;
            for (int seed = 0; seed < 500; seed++) {
                TruthStop junction = simulator.simulate(trip, new FogLevel(level), seed)
                        .train(trip.firstLegTrain().number()).orElseThrow()
                        .stopAt(trip.junctionStationCode());
                total += minutesBetween(junction.scheduledArrival(), junction.actualArrival());
            }
            averages.add(total / 500.0);
        }

        assertTrue(averages.get(0) < averages.get(1), averages.toString());
        assertTrue(averages.get(1) < averages.get(2), averages.toString());
        assertTrue(averages.get(2) < averages.get(3), averages.toString());
    }

    @Test
    void actualEventsIncreaseAndDeparturesNeverPrecedeSchedule() {
        TruthRun run = simulator.simulate(trip, new FogLevel(0.9), 17L);

        for (SimulatedTrain train : run.trains().values()) {
            OffsetDateTime previous = null;
            for (TruthStop stop : train.stops()) {
                if (stop.actualArrival() != null) {
                    if (previous != null) {
                        assertTrue(stop.actualArrival().isAfter(previous), train.trainNumber() + " arrival at " + stop.stationCode());
                    }
                    previous = stop.actualArrival();
                }
                if (stop.actualDeparture() != null) {
                    assertFalse(stop.actualDeparture().isBefore(stop.scheduledDeparture()),
                            train.trainNumber() + " departs early at " + stop.stationCode());
                    if (previous != null) {
                        assertTrue(stop.actualDeparture().isAfter(previous), train.trainNumber() + " departure at " + stop.stationCode());
                    }
                    previous = stop.actualDeparture();
                }
            }
        }
    }

    @Test
    void worseningFogKeepsAllPastEventsAndChangesFutureTruth() {
        TruthRun original = simulator.simulate(trip, new FogLevel(0.2), 31L);
        OffsetDateTime changeAt = original.train(trip.secondLegTrain().number()).orElseThrow()
                .stopAt(trip.junctionStationCode()).actualDeparture();
        TruthRun changed = simulator.worsenFog(original, changeAt, new FogLevel(0.9));

        for (String trainNumber : original.trains().keySet()) {
            List<TruthStop> oldStops = original.train(trainNumber).orElseThrow().stops();
            List<TruthStop> newStops = changed.train(trainNumber).orElseThrow().stops();
            for (int index = 0; index < oldStops.size(); index++) {
                TruthStop oldStop = oldStops.get(index);
                TruthStop newStop = newStops.get(index);
                if (oldStop.actualArrival() != null && !oldStop.actualArrival().isAfter(changeAt)) {
                    assertEquals(oldStop.actualArrival(), newStop.actualArrival());
                }
                if (oldStop.actualDeparture() != null && !oldStop.actualDeparture().isAfter(changeAt)) {
                    assertEquals(oldStop.actualDeparture(), newStop.actualDeparture());
                }
            }
        }
        var oldDestination = original.train(trip.secondLegTrain().number()).orElseThrow()
                .stopAt(trip.destinationStationCode()).actualArrival();
        var newDestination = changed.train(trip.secondLegTrain().number()).orElseThrow()
                .stopAt(trip.destinationStationCode()).actualArrival();
        assertNotEquals(oldDestination, newDestination);
        assertEquals(changeAt, changed.train(trip.secondLegTrain().number()).orElseThrow()
                .stopAt(trip.junctionStationCode()).actualDeparture());
    }

    @Test
    void predictorSourcesCannotImportSimulatorTruthOrConfiguration() throws Exception {
        var predictorSources = java.nio.file.Path.of("src", "main", "java", "com", "fogmode", "core", "predictor");
        if (!java.nio.file.Files.exists(predictorSources)) {
            return;
        }
        try (var paths = java.nio.file.Files.walk(predictorSources)) {
            List<String> forbidden = paths.filter(java.nio.file.Files::isRegularFile)
                    .filter(path -> path.toString().endsWith(".java"))
                    .filter(path -> {
                        try {
                            String source = java.nio.file.Files.readString(path);
                            return source.matches("(?s).*\\bimport\\s+(?:static\\s+)?com\\.fogmode\\.core\\.simulator\\.(?:(?:SimulatorConfig|TruthRun)[^;]*;|\\*\\s*;).*");
                        } catch (Exception exception) {
                            throw new IllegalStateException("Could not inspect predictor source " + path, exception);
                        }
                    })
                    .map(java.nio.file.Path::toString)
                    .toList();
            assertTrue(forbidden.isEmpty(), "Predictor must not import simulator truth/config: " + forbidden);
        }
    }

    private static double minutesBetween(OffsetDateTime from, OffsetDateTime to) {
        return java.time.Duration.between(from, to).toNanos() / (double) SimulatorConfig.NANOS_PER_MINUTE;
    }
}
