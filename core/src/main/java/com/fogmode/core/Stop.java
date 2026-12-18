package com.fogmode.core;

import java.time.LocalTime;

public record Stop(
        String stationCode,
        LocalTime arrival,
        LocalTime departure,
        int dayNumber,
        int distanceKm) {
}
