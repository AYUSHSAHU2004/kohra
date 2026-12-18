package com.fogmode.core.simulator;

import com.fogmode.core.Trip;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Collections;
import java.util.LinkedHashMap;

/** The simulator's hidden, immutable record of what happened to the trains. */
public final class TruthRun {
    private final Trip trip;
    private final long seed;
    private final FogLevel initialFog;
    private final Map<String, SimulatedTrain> trainsByNumber;
    private final List<String> backupTrainNumbers;
    private final ConnectionOutcome outcome;
    private final List<FogChange> fogChanges;

    TruthRun(
            Trip trip,
            long seed,
            FogLevel initialFog,
            Map<String, SimulatedTrain> trainsByNumber,
            List<String> backupTrainNumbers,
            ConnectionOutcome outcome,
            List<FogChange> fogChanges) {
        this.trip = trip;
        this.seed = seed;
        this.initialFog = initialFog;
        this.trainsByNumber = Collections.unmodifiableMap(new LinkedHashMap<>(trainsByNumber));
        this.backupTrainNumbers = List.copyOf(backupTrainNumbers);
        this.outcome = outcome;
        this.fogChanges = List.copyOf(fogChanges);
    }

    public Trip trip() {
        return trip;
    }

    public long seed() {
        return seed;
    }

    public FogLevel initialFog() {
        return initialFog;
    }

    public Map<String, SimulatedTrain> trains() {
        return trainsByNumber;
    }

    public Optional<SimulatedTrain> train(String trainNumber) {
        return Optional.ofNullable(trainsByNumber.get(trainNumber));
    }

    public List<SimulatedTrain> backupTrains() {
        return backupTrainNumbers.stream().map(trainsByNumber::get).toList();
    }

    public ConnectionOutcome outcome() {
        return outcome;
    }

    List<String> backupTrainNumbers() {
        return backupTrainNumbers;
    }

    List<FogChange> fogChanges() {
        return fogChanges;
    }

    FogLevel fogAt(OffsetDateTime time) {
        FogLevel level = initialFog;
        for (FogChange change : fogChanges) {
            if (change.atTime().isAfter(time)) {
                break;
            }
            level = change.level();
        }
        return level;
    }
}
