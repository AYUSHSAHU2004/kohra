package com.fogmode.core.simulator;

import java.time.OffsetDateTime;

public record TruthStop(
        String stationCode,
        OffsetDateTime scheduledArrival,
        OffsetDateTime actualArrival,
        OffsetDateTime scheduledDeparture,
        OffsetDateTime actualDeparture,
        int distanceKm) {
}
