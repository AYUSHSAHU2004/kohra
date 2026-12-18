package com.fogmode.core;

import org.junit.jupiter.api.Test;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TimetableTest {
    private final Timetable timetable = new TimetableLoader().load();

    @Test
    void loadsThreeArrivalsAndFiveDeparturesWithSources() {
        assertEquals(8, timetable.trains().size());
        assertEquals(3, List.of("12424", "12314", "12302").stream()
                .filter(number -> timetable.train(number).map(train -> hasStop(train, "NDLS") && hasStop(train, "DDU")).orElse(false))
                .count());
        assertEquals(5, List.of("12306", "12310", "12394", "12392", "12304").stream()
                .filter(number -> timetable.train(number).map(train -> hasStop(train, "DDU") && hasStop(train, "PNBE")).orElse(false))
                .count());
        assertTrue(timetable.trains().stream().allMatch(train -> !train.source().isEmpty()));
        assertTrue(timetable.trains().stream().allMatch(train -> train.checkedOn().equals(LocalDate.of(2026, 12, 18))));

        Trip confirmedRoute = new Trip(
                timetable.train("12424").orElseThrow(), "NDLS", "DDU",
                timetable.train("12306").orElseThrow(), "PNBE",
                LocalDate.of(2026, 12, 19), 5, 12, 25);
        assertTrue(timetable.validateTrip(confirmedRoute).isEmpty());
    }

    @Test
    void convertsOvernightDayNumberIntoFullDateTime() {
        Train train = timetable.train("12424").orElseThrow();
        Stop junction = stopAt(train, "DDU");
        LocalDate originDate = LocalDate.of(2026, 12, 18);

        OffsetDateTime arrival = Timetable.scheduledAt(train, junction, originDate, false);

        assertEquals(OffsetDateTime.of(2026, 12, 19, 1, 13, 0, 0, ZoneOffset.ofHoursMinutes(5, 30)), arrival);
    }

    @Test
    void findsOriginDateFromJunctionDayForEachTrain() {
        LocalDate saturdayAtDdu = LocalDate.of(2026, 12, 19);
        Train fridayOrigin = timetable.train("12306").orElseThrow();
        Train wednesdayThursdaySaturdaySundayService = timetable.train("12304").orElseThrow();
        Train sameDayOrigin = new Train(
                "99997", "Same-day test", "DDU", "PNBE", Set.of(DayOfWeek.SATURDAY), List.of("test"),
                LocalDate.of(2026, 12, 18), List.of(
                new Stop("DDU", null, LocalTime.of(4, 0), 1, 0),
                new Stop("PNBE", LocalTime.of(7, 0), null, 1, 200)));

        assertEquals(LocalDate.of(2026, 12, 18),
                Timetable.originDateForJunction(fridayOrigin, "DDU", saturdayAtDdu));
        assertEquals(LocalDate.of(2026, 12, 18),
                Timetable.originDateForJunction(wednesdayThursdaySaturdaySundayService, "DDU", saturdayAtDdu));
        assertFalse(wednesdayThursdaySaturdaySundayService.runningDays()
                .contains(Timetable.originDateForJunction(wednesdayThursdaySaturdaySundayService, "DDU", saturdayAtDdu).getDayOfWeek()));
        assertEquals(saturdayAtDdu, Timetable.originDateForJunction(sameDayOrigin, "DDU", saturdayAtDdu));

        LocalDate sundayAtDdu = LocalDate.of(2026, 12, 20);
        assertEquals(LocalDate.of(2026, 12, 19),
                Timetable.originDateForJunction(wednesdayThursdaySaturdaySundayService, "DDU", sundayAtDdu));
        assertTrue(wednesdayThursdaySaturdaySundayService.runningDays()
                .contains(Timetable.originDateForJunction(wednesdayThursdaySaturdaySundayService, "DDU", sundayAtDdu).getDayOfWeek()));
    }

    @Test
    void rejectsInvalidOrderOfTimes() {
        Train invalid = testTrain(List.of(
                new Stop("NDLS", null, LocalTime.of(16, 0), 1, 0),
                new Stop("DDU", LocalTime.of(15, 50), LocalTime.of(15, 55), 1, 788)));

        List<String> errors = TimetableValidator.validateTrain(invalid, timetable.stations());

        assertTrue(errors.stream().anyMatch(error -> error.contains("schedule does not increase at DDU")));
    }

    @Test
    void reportsUnknownStationCode() {
        Train invalid = testTrain(List.of(
                new Stop("NDLS", null, LocalTime.of(16, 0), 1, 0),
                new Stop("ZZZ", LocalTime.of(17, 0), LocalTime.of(17, 1), 1, 10)));

        List<String> errors = TimetableValidator.validateTrain(invalid, timetable.stations());

        assertTrue(errors.stream().anyMatch(error -> error.contains("unknown station code ZZZ")));
    }

    @Test
    void rejectsTripWhoseSecondLegDoesNotMeetAtJunction() {
        Train secondLeg = new Train(
                "99999", "Test", "SSB", "HWH", Set.of(DayOfWeek.FRIDAY), List.of("test"),
                LocalDate.of(2026, 12, 18), List.of(
                new Stop("SSB", null, LocalTime.of(16, 0), 1, 0),
                new Stop("PNBE", LocalTime.of(8, 0), null, 2, 1000)));
        Trip trip = new Trip(
                timetable.train("12424").orElseThrow(), "NDLS", "DDU", secondLeg, "PNBE",
                LocalDate.of(2026, 12, 19), 5, 12, 25);

        List<String> errors = timetable.validateTrip(trip);

        assertTrue(errors.stream().anyMatch(error -> error.contains("must run from junction DDU to destination PNBE")));
    }

    @Test
    void rejectsSecondLegScheduledBeforeFirstLegArrives() {
        Trip trip = new Trip(
                timetable.train("12394").orElseThrow(), "NDLS", "DDU",
                timetable.train("12310").orElseThrow(), "PNBE",
                LocalDate.of(2026, 12, 19), 5, 12, 25);

        List<String> errors = timetable.validateTrip(trip);

        assertTrue(errors.stream().anyMatch(error -> error.contains("must leave junction DDU after first train 12394 arrives")));
    }

    @Test
    void rejectsTripWhoseSecondTrainDoesNotRunOnItsOriginDate() {
        Trip trip = new Trip(
                timetable.train("12424").orElseThrow(), "NDLS", "DDU",
                timetable.train("12304").orElseThrow(), "PNBE",
                LocalDate.of(2026, 12, 19), 5, 12, 25);

        List<String> errors = timetable.validateTrip(trip);

        assertTrue(errors.stream().anyMatch(error -> error.contains("second train 12304 does not run on its origin date 2026-12-18 (FRIDAY)")));
    }

    @Test
    void listsLaterRunningTrainsInTimeOrderAndSkipsWrongOriginDay() {
        LocalDate saturdayAtDdu = LocalDate.of(2026, 12, 19);
        OffsetDateTime after = OffsetDateTime.of(2026, 12, 19, 1, 10, 0, 0, ZoneOffset.ofHoursMinutes(5, 30));

        List<String> laterTrainNumbers = timetable.laterTrainsFrom("DDU", "PNBE", saturdayAtDdu, after)
                .stream()
                .map(Train::number)
                .toList();

        assertEquals(List.of("12306", "12310", "12394", "12392"), laterTrainNumbers);
        assertFalse(laterTrainNumbers.contains("12304"));
    }

    private static boolean hasStop(Train train, String stationCode) {
        return train.stops().stream().anyMatch(stop -> stop.stationCode().equals(stationCode));
    }

    private static Stop stopAt(Train train, String stationCode) {
        return train.stops().stream()
                .filter(stop -> stop.stationCode().equals(stationCode))
                .findFirst()
                .orElseThrow();
    }

    private static Train testTrain(List<Stop> stops) {
        return new Train("99998", "Test", "NDLS", "DDU", Set.of(DayOfWeek.FRIDAY), List.of("test"),
                LocalDate.of(2026, 12, 18), stops);
    }
}
