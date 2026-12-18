package com.fogmode.core;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

public record Train(
        String number,
        String name,
        String originStationCode,
        String destinationStationCode,
        Set<DayOfWeek> runningDays,
        List<String> source,
        LocalDate checkedOn,
        List<Stop> stops) {

    public Train {
        runningDays = Set.copyOf(runningDays);
        source = List.copyOf(source);
        stops = List.copyOf(stops);
    }
}
