package com.fogmode.core.simulator;

import com.fogmode.core.Train;

import java.util.List;

public record SimulatedTrain(Train train, List<TruthStop> stops) {
    public SimulatedTrain {
        stops = List.copyOf(stops);
    }

    public String trainNumber() {
        return train.number();
    }

    public TruthStop stopAt(String stationCode) {
        return stops.stream()
                .filter(stop -> stop.stationCode().equals(stationCode))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException(
                        "Train " + train.number() + " has no simulated stop at " + stationCode));
    }
}
