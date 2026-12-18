package com.fogmode.core;

import java.time.LocalDate;

public record Trip(
        Train firstLegTrain,
        String boardingStationCode,
        String junctionStationCode,
        Train secondLegTrain,
        String destinationStationCode,
        LocalDate junctionDate,
        int platformChangeMinMinutes,
        int platformChangeUsualMinutes,
        int platformChangeMaxMinutes) {
}
