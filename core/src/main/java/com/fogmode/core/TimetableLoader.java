package com.fogmode.core;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;

public final class TimetableLoader {
    private static final String STATIONS_RESOURCE = "/timetable/stations.json";
    private static final String TRAINS_RESOURCE = "/timetable/trains.json";

    public Timetable load() {
        List<Station> stations = readStations(readResource(STATIONS_RESOURCE));
        List<Train> trains = readTrains(readResource(TRAINS_RESOURCE));
        return new Timetable(stations, trains);
    }

    private String readResource(String resourcePath) {
        try (InputStream stream = TimetableLoader.class.getResourceAsStream(resourcePath)) {
            if (stream == null) {
                throw new IllegalStateException("Timetable resource not found: " + resourcePath);
            }
            return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException exception) {
            throw new IllegalStateException("Could not read timetable resource " + resourcePath, exception);
        }
    }

    private List<Station> readStations(String json) {
        List<Station> stations = new ArrayList<>();
        for (Object item : array(JsonParser.parse(json), "stations")) {
            Map<String, Object> value = object(item, "station");
            stations.add(new Station(string(value, "code"), string(value, "name")));
        }
        return stations;
    }

    private List<Train> readTrains(String json) {
        List<Train> trains = new ArrayList<>();
        for (Object item : array(JsonParser.parse(json), "trains")) {
            Map<String, Object> value = object(item, "train");
            EnumSet<DayOfWeek> runningDays = EnumSet.noneOf(DayOfWeek.class);
            for (Object day : array(value.get("runningDays"), "runningDays")) {
                runningDays.add(DayOfWeek.valueOf(asString(day, "running day")));
            }

            List<String> sources = new ArrayList<>();
            for (Object source : array(value.get("source"), "source")) {
                sources.add(asString(source, "source"));
            }

            List<Stop> stops = new ArrayList<>();
            for (Object stopItem : array(value.get("stops"), "stops")) {
                Map<String, Object> stop = object(stopItem, "stop");
                stops.add(new Stop(
                        string(stop, "stationCode"),
                        optionalTime(stop.get("arrival"), "arrival"),
                        optionalTime(stop.get("departure"), "departure"),
                        integer(stop, "dayNumber"),
                        integer(stop, "distanceKm")));
            }

            trains.add(new Train(
                    string(value, "number"),
                    string(value, "name"),
                    string(value, "originStationCode"),
                    string(value, "destinationStationCode"),
                    runningDays,
                    sources,
                    LocalDate.parse(string(value, "checkedOn")),
                    stops));
        }
        return trains;
    }

    private static LocalTime optionalTime(Object value, String field) {
        return value == null ? null : LocalTime.parse(asString(value, field));
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> object(Object value, String field) {
        if (value instanceof Map<?, ?>) {
            return (Map<String, Object>) value;
        }
        throw new IllegalArgumentException("Expected an object for " + field);
    }

    @SuppressWarnings("unchecked")
    private static List<Object> array(Object value, String field) {
        if (value instanceof List<?>) {
            return (List<Object>) value;
        }
        throw new IllegalArgumentException("Expected an array for " + field);
    }

    private static String string(Map<String, Object> value, String field) {
        return asString(value.get(field), field);
    }

    private static String asString(Object value, String field) {
        if (value instanceof String text) {
            return text;
        }
        throw new IllegalArgumentException("Expected a string for " + field);
    }

    private static int integer(Map<String, Object> value, String field) {
        Object fieldValue = value.get(field);
        if (fieldValue instanceof Integer number) {
            return number;
        }
        throw new IllegalArgumentException("Expected an integer for " + field);
    }
}
