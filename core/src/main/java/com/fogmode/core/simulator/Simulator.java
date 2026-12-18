package com.fogmode.core.simulator;

import com.fogmode.core.Stop;
import com.fogmode.core.Timetable;
import com.fogmode.core.Train;
import com.fogmode.core.Trip;

import java.time.Duration;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/** Creates deterministic hidden train truth from timetable data, fog and a seed. */
public final class Simulator {
    private final Timetable timetable;

    public Simulator(Timetable timetable) {
        this.timetable = timetable;
    }

    public TruthRun simulate(Trip trip, FogLevel fog, long seed) {
        List<String> errors = timetable.validateTrip(trip);
        if (!errors.isEmpty()) {
            throw new IllegalArgumentException("Invalid trip:\n - " + String.join("\n - ", errors));
        }

        OffsetDateTime chosenDeparture = scheduledAtJunction(
                trip.secondLegTrain(), trip.junctionStationCode(), trip.junctionDate(), true);
        List<Train> choices = timetable.laterTrainsFrom(
                trip.junctionStationCode(), trip.destinationStationCode(), trip.junctionDate(),
                chosenDeparture);

        Map<String, Train> included = new LinkedHashMap<>();
        included.put(trip.firstLegTrain().number(), trip.firstLegTrain());
        included.put(trip.secondLegTrain().number(), trip.secondLegTrain());
        choices.forEach(train -> included.put(train.number(), train));

        List<String> backupNumbers = choices.stream().map(Train::number).toList();
        Map<String, SimulatedTrain> simulated = new LinkedHashMap<>();
        for (Train train : included.values()) {
            LocalDate originDate = Timetable.originDateForJunction(
                    train, trip.junctionStationCode(), trip.junctionDate());
            simulated.put(train.number(), simulateTrain(train, originDate, fog, seed, List.of()));
        }

        ConnectionOutcome outcome = connectionOutcome(trip, simulated, seed);
        return new TruthRun(trip, seed, fog, simulated, backupNumbers, outcome, List.of());
    }

    /** Returns a new run with a step change in fog; prior event times remain deterministic and unchanged. */
    public TruthRun worsenFog(TruthRun previous, OffsetDateTime atTime, FogLevel newLevel) {
        FogLevel then = previous.fogAt(atTime);
        if (newLevel.value() < then.value()) {
            throw new IllegalArgumentException("worsenFog requires a level at least as high as the current fog");
        }

        List<FogChange> changes = new ArrayList<>(previous.fogChanges());
        changes.removeIf(change -> change.atTime().equals(atTime));
        changes.add(new FogChange(atTime, newLevel));
        changes.sort(Comparator.comparing(FogChange::atTime));

        Trip trip = previous.trip();
        Map<String, Train> included = new LinkedHashMap<>();
        previous.trains().values().forEach(value -> included.put(value.trainNumber(), value.train()));
        Map<String, SimulatedTrain> simulated = new LinkedHashMap<>();
        for (Train train : included.values()) {
            LocalDate originDate = Timetable.originDateForJunction(
                    train, trip.junctionStationCode(), trip.junctionDate());
            simulated.put(train.number(), simulateTrain(train, originDate, previous.initialFog(), previous.seed(), changes));
        }

        ConnectionOutcome outcome = connectionOutcome(trip, simulated, previous.seed());
        return new TruthRun(trip, previous.seed(), previous.initialFog(), simulated,
                previous.backupTrainNumbers(), outcome, changes);
    }

    private SimulatedTrain simulateTrain(
            Train train, LocalDate originDate, FogLevel initialFog, long seed, List<FogChange> changes) {
        List<ScheduledStop> scheduled = new ArrayList<>();
        for (Stop stop : train.stops()) {
            scheduled.add(new ScheduledStop(
                    stop,
                    stop.arrival() == null ? null : Timetable.scheduledAt(train, stop, originDate, false),
                    stop.departure() == null ? null : Timetable.scheduledAt(train, stop, originDate, true)));
        }

        List<TruthStop> actual = new ArrayList<>();
        double delayMinutes = 0.0;
        OffsetDateTime previousActualDeparture = null;
        for (int i = 0; i < scheduled.size(); i++) {
            ScheduledStop current = scheduled.get(i);
            OffsetDateTime actualArrival = null;
            if (current.arrival() != null) {
                if (i > 0) {
                    ScheduledStop previous = scheduled.get(i - 1);
                    double sectionMinutes = Duration.between(previous.departure(), current.arrival()).toNanos()
                            / (SimulatorConfig.MINUTES_PER_HOUR * SimulatorConfig.NANOS_PER_MINUTE);
                    double priorDelay = delayMinutes;
                    FogLevel sectionFog = fogAt(current, previousActualDeparture, initialFog, changes);
                    double generated = sectionDelayMinutes(seed, train.number(), i - 1, sectionMinutes,
                            sectionFog, previousActualDeparture)
                            * heavyFogDelayMultiplier(sectionFog);
                    double recovery = recoveryMinutes(seed, train.number(), i - 1);
                    delayMinutes = Math.max(0.0, priorDelay + generated - recovery);
                    double minPhysicallyPossible = Math.max(0.0, priorDelay
                            - Math.max(0.0, sectionMinutes - SimulatorConfig.MINIMUM_MOVING_MARGIN_MINUTES));
                    delayMinutes = Math.max(delayMinutes, minPhysicallyPossible);
                }
                actualArrival = current.arrival().plus(durationForMinutes(delayMinutes));
                if (previousActualDeparture != null
                        && !actualArrival.isAfter(previousActualDeparture)) {
                    actualArrival = previousActualDeparture.plusNanos(SimulatorConfig.MINIMUM_MOVING_MARGIN_NANOS);
                    delayMinutes = minutesBetween(current.arrival(), actualArrival);
                }
            }

            OffsetDateTime actualDeparture = null;
            if (current.departure() != null) {
                if (i == 0) {
                    FogLevel startFog = fogAt(current.departure(), initialFog, changes);
                    delayMinutes = startDelayMinutes(seed, train.number(), startFog, current.departure());
                }
                actualDeparture = current.departure().plus(durationForMinutes(delayMinutes));
                if (actualArrival != null && !actualDeparture.isAfter(actualArrival)) {
                    actualDeparture = actualArrival.plusNanos(SimulatorConfig.MINIMUM_MOVING_MARGIN_NANOS);
                    delayMinutes = minutesBetween(current.departure(), actualDeparture);
                }
                if (actualDeparture.isBefore(current.departure())) {
                    actualDeparture = current.departure();
                }
            }

            actual.add(new TruthStop(current.stop().stationCode(), current.arrival(), actualArrival,
                    current.departure(), actualDeparture, current.stop().distanceKm()));
            if (actualDeparture != null) {
                previousActualDeparture = actualDeparture;
            }
        }
        return new SimulatedTrain(train, actual);
    }

    private static FogLevel fogAt(
            ScheduledStop current, OffsetDateTime eventTime, FogLevel initial, List<FogChange> changes) {
        if (eventTime != null) {
            FogLevel level = initial;
            for (FogChange change : changes) {
                if (change.atTime().isAfter(eventTime)) {
                    break;
                }
                level = change.level();
            }
            return level;
        }
        return fogAt(current.departure() != null ? current.departure() : current.arrival(), initial, changes);
    }

    private static FogLevel fogAt(OffsetDateTime time, FogLevel initial, List<FogChange> changes) {
        FogLevel level = initial;
        for (FogChange change : changes) {
            if (change.atTime().isAfter(time)) {
                break;
            }
            level = change.level();
        }
        return level;
    }

    private static double startDelayMinutes(long seed, String train, FogLevel fog, OffsetDateTime at) {
        double severity = fog.timeOfDaySeverity(at);
        double mean = SimulatorConfig.START_DELAY_MEAN_MINUTES
                + fog.value() * severity * SimulatorConfig.START_FOG_DELAY_MEAN_MINUTES;
        double delay = exponential(seed, train + "|start|amount", mean);
        double shockProbability = SimulatorConfig.START_SHOCK_PROBABILITY * (1.0 + fog.value() * severity);
        if (uniform(seed, train + "|start|shock-event") < shockProbability) {
            delay += exponential(seed, train + "|start|shock-size", SimulatorConfig.START_SHOCK_MEAN_MINUTES);
        }
        return delay;
    }

    private static double sectionDelayMinutes(
            long seed, String train, int section, double runningMinutes, FogLevel fog, OffsetDateTime at) {
        double severity = fog.timeOfDaySeverity(at);
        double mean = runningMinutes / SimulatorConfig.MINUTES_PER_HOUR
                * (SimulatorConfig.CLEAR_SECTION_DELAY_MINUTES_PER_HOUR
                + SimulatorConfig.FOG_SECTION_DELAY_MINUTES_PER_HOUR * fog.value() * severity);
        String key = train + "|section|" + section;
        double delay = exponential(seed, key + "|amount", mean);
        double shockChance = SimulatorConfig.SECTION_SHOCK_BASE_PROBABILITY
                + SimulatorConfig.SECTION_SHOCK_FOG_PROBABILITY * fog.value() * severity;
        if (uniform(seed, key + "|shock-event") < shockChance) {
            double shockMean = SimulatorConfig.SECTION_SHOCK_BASE_MEAN_MINUTES
                    + SimulatorConfig.SECTION_SHOCK_FOG_MEAN_MINUTES * fog.value() * severity;
            delay += exponential(seed, key + "|shock-size", shockMean);
        }
        return delay;
    }

    private static double heavyFogDelayMultiplier(FogLevel fog) {
        double ramp = Math.max(0.0, (fog.value() - SimulatorConfig.HEAVY_FOG_THRESHOLD)
                / SimulatorConfig.HEAVY_FOG_RAMP);
        return 1.0 + SimulatorConfig.HEAVY_FOG_EXTRA_DELAY_SCALE * ramp * ramp;
    }

    private static double recoveryMinutes(long seed, String train, int section) {
        return Math.min(SimulatorConfig.MAX_RECOVERY_MINUTES,
                exponential(seed, train + "|section|" + section + "|recovery",
                        SimulatorConfig.RECOVERY_MEAN_MINUTES));
    }

    private static ConnectionOutcome connectionOutcome(
            Trip trip, Map<String, SimulatedTrain> trains, long seed) {
        SimulatedTrain first = trains.get(trip.firstLegTrain().number());
        SimulatedTrain second = trains.get(trip.secondLegTrain().number());
        OffsetDateTime arrival = first.stopAt(trip.junctionStationCode()).actualArrival();
        OffsetDateTime departure = second.stopAt(trip.junctionStationCode()).actualDeparture();
        double transferMinutes = triangular(seed, trip);
        OffsetDateTime ready = arrival.plus(durationForMinutes(transferMinutes));
        double margin = minutesBetween(ready, departure);
        return new ConnectionOutcome(!ready.isAfter(departure), margin, transferMinutes, arrival, ready, departure);
    }

    private static double triangular(long seed, Trip trip) {
        double minimum = trip.platformChangeMinMinutes();
        double mode = trip.platformChangeUsualMinutes();
        double maximum = trip.platformChangeMaxMinutes();
        if (minimum == maximum) {
            return minimum;
        }
        double unit = uniform(seed, "platform-transfer");
        double split = (mode - minimum) / (maximum - minimum);
        if (unit < split) {
            return minimum + Math.sqrt(unit * (maximum - minimum) * (mode - minimum));
        }
        return maximum - Math.sqrt((1.0 - unit) * (maximum - minimum) * (maximum - mode));
    }

    private static OffsetDateTime scheduledAtJunction(Train train, String junction, LocalDate date, boolean departure) {
        var stop = train.stops().stream().filter(value -> value.stationCode().equals(junction)).findFirst().orElseThrow();
        LocalDate origin = Timetable.originDateForJunction(train, junction, date);
        return Timetable.scheduledAt(train, stop, origin, departure);
    }

    private static double exponential(long seed, String key, double mean) {
        if (mean == 0.0) {
            return 0.0;
        }
        return -mean * Math.log1p(-uniform(seed, key));
    }

    private static double uniform(long seed, String key) {
        return new Random(mix(seed, key)).nextDouble();
    }

    private static long mix(long seed, String key) {
        long hash = seed ^ 0xcbf29ce484222325L;
        for (int index = 0; index < key.length(); index++) {
            hash ^= key.charAt(index);
            hash *= 0x100000001b3L;
        }
        hash ^= hash >>> 33;
        hash *= 0xff51afd7ed558ccdL;
        hash ^= hash >>> 33;
        hash *= 0xc4ceb9fe1a85ec53L;
        return hash ^ (hash >>> 33);
    }

    private static Duration durationForMinutes(double minutes) {
        return Duration.ofNanos(Math.max(0L, Math.round(minutes * SimulatorConfig.NANOS_PER_MINUTE)));
    }

    private static double minutesBetween(OffsetDateTime from, OffsetDateTime to) {
        return Duration.between(from, to).toNanos() / (double) SimulatorConfig.NANOS_PER_MINUTE;
    }

    private record ScheduledStop(Stop stop, OffsetDateTime arrival, OffsetDateTime departure) {
    }
}
