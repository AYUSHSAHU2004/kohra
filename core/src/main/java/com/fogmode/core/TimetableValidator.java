package com.fogmode.core;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public final class TimetableValidator {
    private static final LocalDate SCHEDULE_BASE_DATE = LocalDate.of(2000, 1, 1);

    private TimetableValidator() {
    }

    public static List<String> validateTrain(Train train, Map<String, Station> stations) {
        List<String> errors = new ArrayList<>();
        if (train.stops().isEmpty()) {
            return List.of("Train " + train.number() + " has no stops");
        }
        if (train.runningDays().isEmpty()) {
            errors.add("Train " + train.number() + " has no running days");
        }
        if (train.source().isEmpty()) {
            errors.add("Train " + train.number() + " has no timetable source");
        }
        if (!stations.containsKey(train.originStationCode())) {
            errors.add("Train " + train.number() + " has unknown origin station code " + train.originStationCode());
        }
        if (!stations.containsKey(train.destinationStationCode())) {
            errors.add("Train " + train.number() + " has unknown destination station code " + train.destinationStationCode());
        }
        if (!train.originStationCode().equals(train.stops().getFirst().stationCode())) {
            errors.add("Train " + train.number() + " first stop must match origin " + train.originStationCode());
        }

        LocalDateTime previousEvent = null;
        int previousDistanceKm = -1;
        int previousDayNumber = 0;
        for (Stop stop : train.stops()) {
            if (!stations.containsKey(stop.stationCode())) {
                errors.add("Train " + train.number() + " has unknown station code " + stop.stationCode());
            }
            if (stop.dayNumber() < 1) {
                errors.add("Train " + train.number() + " stop " + stop.stationCode() + " has invalid day number " + stop.dayNumber());
            }
            if (stop.dayNumber() < previousDayNumber) {
                errors.add("Train " + train.number() + " day number decreases at " + stop.stationCode());
            }
            if (stop.distanceKm() < previousDistanceKm) {
                errors.add("Train " + train.number() + " distance decreases at " + stop.stationCode());
            }
            if (stop.arrival() == null && stop.departure() == null) {
                errors.add("Train " + train.number() + " stop " + stop.stationCode() + " has no arrival or departure time");
            }

            LocalDateTime arrival = atScheduleDate(stop.dayNumber(), stop.arrival());
            LocalDateTime departure = atScheduleDate(stop.dayNumber(), stop.departure());
            if (arrival != null && departure != null && departure.isBefore(arrival)) {
                errors.add("Train " + train.number() + " departure is before arrival at " + stop.stationCode());
            }
            LocalDateTime firstEvent = arrival != null ? arrival : departure;
            LocalDateTime lastEvent = departure != null ? departure : arrival;
            if (previousEvent != null && firstEvent != null && !firstEvent.isAfter(previousEvent)) {
                errors.add("Train " + train.number() + " schedule does not increase at " + stop.stationCode());
            }
            previousEvent = lastEvent;
            previousDistanceKm = stop.distanceKm();
            previousDayNumber = stop.dayNumber();
        }
        return List.copyOf(errors);
    }

    public static List<String> validateTrip(Trip trip, Map<String, Station> stations) {
        List<String> errors = new ArrayList<>();
        errors.addAll(validateTrain(trip.firstLegTrain(), stations));
        errors.addAll(validateTrain(trip.secondLegTrain(), stations));

        if (!stations.containsKey(trip.boardingStationCode())) {
            errors.add("Trip boarding station is unknown: " + trip.boardingStationCode());
        }
        if (!stations.containsKey(trip.junctionStationCode())) {
            errors.add("Trip junction station is unknown: " + trip.junctionStationCode());
        }
        if (!stations.containsKey(trip.destinationStationCode())) {
            errors.add("Trip destination station is unknown: " + trip.destinationStationCode());
        }
        if (trip.platformChangeMinMinutes() < 0
                || trip.platformChangeMinMinutes() > trip.platformChangeUsualMinutes()
                || trip.platformChangeUsualMinutes() > trip.platformChangeMaxMinutes()) {
            errors.add("Trip platform-change times must satisfy 0 <= best <= usual <= worst");
        }

        int boardingIndex = indexOf(trip.firstLegTrain(), trip.boardingStationCode());
        int firstJunctionIndex = indexOf(trip.firstLegTrain(), trip.junctionStationCode());
        int secondJunctionIndex = indexOf(trip.secondLegTrain(), trip.junctionStationCode());
        int destinationIndex = indexOf(trip.secondLegTrain(), trip.destinationStationCode());
        if (boardingIndex < 0 || firstJunctionIndex <= boardingIndex) {
            errors.add("First train " + trip.firstLegTrain().number() + " must run from boarding station "
                    + trip.boardingStationCode() + " to junction " + trip.junctionStationCode());
        }
        if (secondJunctionIndex < 0 || destinationIndex <= secondJunctionIndex) {
            errors.add("Second train " + trip.secondLegTrain().number() + " must run from junction "
                    + trip.junctionStationCode() + " to destination " + trip.destinationStationCode());
        }

        Stop firstJunction = stopAt(trip.firstLegTrain(), trip.junctionStationCode());
        Stop secondJunction = stopAt(trip.secondLegTrain(), trip.junctionStationCode());
        if (firstJunction == null || firstJunction.arrival() == null) {
            errors.add("First train " + trip.firstLegTrain().number() + " has no arrival at junction " + trip.junctionStationCode());
        }
        if (secondJunction == null || secondJunction.departure() == null) {
            errors.add("Second train " + trip.secondLegTrain().number() + " has no departure from junction " + trip.junctionStationCode());
        }
        validateRunningDay(trip.firstLegTrain(), trip.junctionStationCode(), trip.junctionDate(), "first", errors);
        validateRunningDay(trip.secondLegTrain(), trip.junctionStationCode(), trip.junctionDate(), "second", errors);

        if (firstJunction != null && firstJunction.arrival() != null
                && secondJunction != null && secondJunction.departure() != null) {
            LocalDate firstOriginDate = Timetable.originDateForJunction(
                    trip.firstLegTrain(), trip.junctionStationCode(), trip.junctionDate());
            LocalDate secondOriginDate = Timetable.originDateForJunction(
                    trip.secondLegTrain(), trip.junctionStationCode(), trip.junctionDate());
            LocalDateTime firstArrival = atServiceDate(firstJunction, firstOriginDate, firstJunction.arrival());
            LocalDateTime secondDeparture = atServiceDate(secondJunction, secondOriginDate, secondJunction.departure());
            if (!secondDeparture.isAfter(firstArrival)) {
                errors.add("Second train " + trip.secondLegTrain().number() + " must leave junction "
                        + trip.junctionStationCode() + " after first train " + trip.firstLegTrain().number() + " arrives");
            }
        }
        return List.copyOf(errors);
    }

    private static void validateRunningDay(
            Train train,
            String junctionCode,
            LocalDate junctionDate,
            String legName,
            List<String> errors) {
        if (stopAt(train, junctionCode) == null) {
            return;
        }
        LocalDate originDate = Timetable.originDateForJunction(train, junctionCode, junctionDate);
        DayOfWeek originDay = originDate.getDayOfWeek();
        if (!train.runningDays().contains(originDay)) {
            errors.add(legName + " train " + train.number() + " does not run on its origin date "
                    + originDate + " (" + originDay + ")");
        }
    }

    private static int indexOf(Train train, String stationCode) {
        for (int i = 0; i < train.stops().size(); i++) {
            if (train.stops().get(i).stationCode().equals(stationCode)) {
                return i;
            }
        }
        return -1;
    }

    private static Stop stopAt(Train train, String stationCode) {
        int index = indexOf(train, stationCode);
        return index < 0 ? null : train.stops().get(index);
    }

    private static LocalDateTime atScheduleDate(int dayNumber, LocalTime time) {
        return time == null ? null : SCHEDULE_BASE_DATE.plusDays(dayNumber - 1L).atTime(time);
    }

    private static LocalDateTime atServiceDate(Stop stop, LocalDate originDate, LocalTime time) {
        return originDate.plusDays(stop.dayNumber() - 1L).atTime(time);
    }
}
