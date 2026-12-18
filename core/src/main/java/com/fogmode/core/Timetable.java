package com.fogmode.core;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public final class Timetable {
    private static final ZoneOffset INDIA_OFFSET = ZoneOffset.ofHoursMinutes(5, 30);

    private final Map<String, Station> stations;
    private final Map<String, Train> trainsByNumber;
    private final List<Train> trains;

    public Timetable(List<Station> stations, List<Train> trains) {
        this.stations = indexStations(stations);
        this.trains = List.copyOf(trains);
        this.trainsByNumber = indexTrains(trains);

        List<String> errors = new ArrayList<>();
        for (Train train : trains) {
            errors.addAll(TimetableValidator.validateTrain(train, this.stations));
        }
        if (!errors.isEmpty()) {
            throw new IllegalArgumentException("Invalid timetable:\n - " + String.join("\n - ", errors));
        }
    }

    public Map<String, Station> stations() {
        return stations;
    }

    public List<Train> trains() {
        return trains;
    }

    public Optional<Train> train(String number) {
        return Optional.ofNullable(trainsByNumber.get(number));
    }

    public Optional<Station> station(String code) {
        return Optional.ofNullable(stations.get(code));
    }

    public List<String> validateTrip(Trip trip) {
        return TimetableValidator.validateTrip(trip, stations);
    }

    /**
     * Lists scheduled services from a junction to the destination that depart
     * strictly after the supplied time. Weekly running days are checked against
     * each train's calculated origin date, which can differ between trains.
     */
    public List<Train> laterTrainsFrom(
            String junctionCode,
            String destinationCode,
            LocalDate junctionDate,
            OffsetDateTime afterTime) {
        List<Train> candidates = new ArrayList<>();
        for (Train train : trains) {
            Stop junctionStop = findStop(train, junctionCode);
            if (junctionStop == null || junctionStop.departure() == null
                    || !hasStopAfter(train, junctionCode, destinationCode)) {
                continue;
            }

            LocalDate originDate = originDateForJunction(train, junctionCode, junctionDate);
            DayOfWeek originDay = originDate.getDayOfWeek();
            if (!train.runningDays().contains(originDay)) {
                continue;
            }

            OffsetDateTime departure = scheduledAt(junctionStop, originDate, junctionStop.departure());
            if (departure.isAfter(afterTime)) {
                candidates.add(train);
            }
        }

        candidates.sort(Comparator.comparing(train -> departureAt(train, junctionCode, junctionDate)));
        return List.copyOf(candidates);
    }

    public static LocalDate originDateForJunction(Train train, String junctionCode, LocalDate junctionDate) {
        Stop junctionStop = findStop(train, junctionCode);
        if (junctionStop == null) {
            throw new IllegalArgumentException("Train " + train.number() + " does not stop at junction " + junctionCode);
        }
        return junctionDate.minusDays(junctionStop.dayNumber() - 1L);
    }

    public static OffsetDateTime scheduledAt(Train train, Stop stop, LocalDate originDate, boolean departure) {
        LocalDate date = originDate.plusDays(stop.dayNumber() - 1L);
        var time = departure ? stop.departure() : stop.arrival();
        if (time == null) {
            throw new IllegalArgumentException("Train " + train.number() + " has no "
                    + (departure ? "departure" : "arrival") + " time at " + stop.stationCode());
        }
        return OffsetDateTime.of(date, time, INDIA_OFFSET);
    }

    private OffsetDateTime departureAt(Train train, String junctionCode, LocalDate junctionDate) {
        Stop stop = findStop(train, junctionCode);
        LocalDate originDate = originDateForJunction(train, junctionCode, junctionDate);
        return scheduledAt(train, stop, originDate, true);
    }

    private static OffsetDateTime scheduledAt(Stop stop, LocalDate originDate, java.time.LocalTime time) {
        return OffsetDateTime.of(originDate.plusDays(stop.dayNumber() - 1L), time, INDIA_OFFSET);
    }

    private static boolean hasStopAfter(Train train, String junctionCode, String destinationCode) {
        int junctionIndex = indexOf(train, junctionCode);
        int destinationIndex = indexOf(train, destinationCode);
        return junctionIndex >= 0 && destinationIndex > junctionIndex;
    }

    private static int indexOf(Train train, String stationCode) {
        for (int i = 0; i < train.stops().size(); i++) {
            if (train.stops().get(i).stationCode().equals(stationCode)) {
                return i;
            }
        }
        return -1;
    }

    private static Stop findStop(Train train, String stationCode) {
        int index = indexOf(train, stationCode);
        return index < 0 ? null : train.stops().get(index);
    }

    private static Map<String, Station> indexStations(List<Station> stations) {
        Map<String, Station> indexed = new HashMap<>();
        for (Station station : stations) {
            if (indexed.putIfAbsent(station.code(), station) != null) {
                throw new IllegalArgumentException("Duplicate station code: " + station.code());
            }
        }
        return Map.copyOf(indexed);
    }

    private static Map<String, Train> indexTrains(List<Train> trains) {
        Map<String, Train> indexed = new HashMap<>();
        for (Train train : trains) {
            if (indexed.putIfAbsent(train.number(), train) != null) {
                throw new IllegalArgumentException("Duplicate train number: " + train.number());
            }
        }
        return Map.copyOf(indexed);
    }
}
