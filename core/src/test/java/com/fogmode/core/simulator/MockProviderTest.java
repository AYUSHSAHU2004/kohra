package com.fogmode.core.simulator;

import com.fogmode.core.Timetable;
import com.fogmode.core.TimetableLoader;
import com.fogmode.core.Trip;
import com.fogmode.core.readings.DataQuality;
import com.fogmode.core.readings.Reading;
import com.fogmode.core.readings.ReadingAge;
import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MockProviderTest {
    private final Timetable timetable = new TimetableLoader().load();
    private final Simulator simulator = new Simulator(timetable);
    private final Trip trip = SimulatorCli.demoTrip(timetable);

    @Test
    void reportsAreDeterministicAndNeverVisibleBeforeReportedAt() {
        TruthRun truth = simulator.simulate(trip, new FogLevel(0.7), 42L);
        DataQuality quality = new DataQuality(0.6);
        MockProvider first = new MockProvider(truth, quality);
        MockProvider second = new MockProvider(truth, quality);
        OffsetDateTime asOf = afterAllTruthAndPossibleReports(truth);
        Set<String> trainNumbers = truth.trains().keySet();
        List<Reading> all = first.readingsReportedUpTo(asOf, trainNumbers);

        assertEquals(all, second.readingsReportedUpTo(asOf, trainNumbers));
        for (Reading reading : all) {
            assertFalse(reading.reportedAt().isBefore(reading.observedAt()));
            assertFalse(first.readingsReportedUpTo(reading.reportedAt().minusNanos(1), trainNumbers)
                    .contains(reading));
        }
    }

    @Test
    void zeroGapReportsEveryStationUpdate() {
        TruthRun truth = simulator.simulate(trip, new FogLevel(0.7), 12L);
        MockProvider provider = new MockProvider(truth, new DataQuality(0.0));
        List<Reading> readings = provider.readingsReportedUpTo(
                afterAllTruthAndPossibleReports(truth), truth.trains().keySet());
        int stationUpdates = truth.trains().values().stream().mapToInt(train -> train.stops().size()).sum();

        assertEquals(stationUpdates, readings.size());
        assertTrue(readings.stream().allMatch(reading -> reading.reportedAt().equals(reading.observedAt())));
    }

    @Test
    void higherGapProducesFewerAndOlderReadingsAcrossSeeds() {
        long lowCount = 0;
        long highCount = 0;
        long lowAgeTotal = 0;
        long highAgeTotal = 0;
        int ageSamples = 0;
        for (int seed = 0; seed < 100; seed++) {
            TruthRun truth = simulator.simulate(trip, new FogLevel(0.7), seed);
            OffsetDateTime asOf = afterAllTruthAndPossibleReports(truth);
            List<Reading> goodFeed = new MockProvider(truth, new DataQuality(0.2))
                    .readingsReportedUpTo(asOf, truth.trains().keySet());
            List<Reading> poorFeed = new MockProvider(truth, new DataQuality(0.8))
                    .readingsReportedUpTo(asOf, truth.trains().keySet());
            lowCount += goodFeed.size();
            highCount += poorFeed.size();

            for (String trainNumber : truth.trains().keySet()) {
                var goodAge = ReadingAge.minutesSinceLastUsefulReading(goodFeed, trainNumber, asOf);
                var poorAge = ReadingAge.minutesSinceLastUsefulReading(poorFeed, trainNumber, asOf);
                if (goodAge.isPresent() && poorAge.isPresent()) {
                    lowAgeTotal += goodAge.getAsLong();
                    highAgeTotal += poorAge.getAsLong();
                    ageSamples++;
                }
            }
        }

        assertTrue(highCount < lowCount, "higher gap reading count should fall: " + lowCount + " -> " + highCount);
        assertTrue(highAgeTotal > lowAgeTotal,
                "higher gap age should rise: " + lowAgeTotal + " -> " + highAgeTotal + " over " + ageSamples + " samples");
    }

    @Test
    void repeatedOldReadingDoesNotResetFreshnessAge() {
        OffsetDateTime now = OffsetDateTime.of(2026, 12, 19, 5, 0, 0, 0, ZoneOffset.ofHoursMinutes(5, 30));
        OffsetDateTime observedAt = now.minusMinutes(20);
        List<Reading> readings = List.of(
                new Reading("12306", "CNB", observedAt, observedAt.plusMinutes(3), 10.0, 4),
                new Reading("12306", "CNB", observedAt, now.minusMinutes(1), 10.0, 9));

        assertEquals(20L, ReadingAge.minutesSinceLastUsefulReading(readings, "12306", now).orElseThrow());
    }

    @Test
    void maximumGapRoundsReportedDelaysToNearestFiveMinutes() {
        TruthRun truth = simulator.simulate(trip, new FogLevel(0.7), 88L);
        List<Reading> readings = new MockProvider(truth, new DataQuality(1.0))
                .readingsReportedUpTo(afterAllTruthAndPossibleReports(truth), truth.trains().keySet());

        assertFalse(readings.isEmpty());
        assertTrue(readings.stream().allMatch(reading -> reading.delayMinutes() % 5.0 == 0.0));
    }

    @Test
    void seed42Fog07Gap06FeedRoundsEveryReportedDelayToNearestFiveMinutes() {
        TruthRun truth = simulator.simulate(trip, new FogLevel(0.7), 42L);
        List<Reading> readings = new MockProvider(truth, new DataQuality(0.6))
                .readingsReportedUpTo(afterAllTruthAndPossibleReports(truth), truth.trains().keySet());

        assertFalse(readings.isEmpty());
        assertTrue(readings.stream().allMatch(reading -> reading.delayMinutes() % 5.0 == 0.0));
    }

    private static OffsetDateTime afterAllTruthAndPossibleReports(TruthRun truth) {
        OffsetDateTime lastEvent = truth.trains().values().stream()
                .flatMap(train -> train.stops().stream())
                .flatMap(stop -> java.util.stream.Stream.of(stop.actualArrival(), stop.actualDeparture()))
                .filter(java.util.Objects::nonNull)
                .max(OffsetDateTime::compareTo)
                .orElseThrow();
        return lastEvent.plusNanos(Math.round(
                (ReadingConfig.MAX_REPORT_DELAY_MINUTES + 1.0) * SimulatorConfig.NANOS_PER_MINUTE));
    }
}
