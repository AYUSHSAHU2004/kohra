package com.fogmode.core.predictor;

import com.fogmode.core.Stop;
import com.fogmode.core.Timetable;
import com.fogmode.core.Train;
import com.fogmode.core.Trip;
import com.fogmode.core.readings.Reading;
import com.fogmode.core.readings.TrainDataProvider;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Random;
import java.util.Set;

/** Estimates connection risk from the timetable, reported readings and delay history only. */
public final class Predictor {
    public static final int FUTURE_COUNT = 5_000;
    private static final double NANOS_PER_MINUTE = 60_000_000_000.0;
    private static final long MINIMUM_MOVING_NANOS = 1_000_000_000L;

    private final Timetable timetable;
    private final DelayHistory history;

    public Predictor(Timetable timetable, DelayHistory history) {
        this.timetable = Objects.requireNonNull(timetable, "timetable");
        this.history = Objects.requireNonNull(history, "history");
    }

    public RiskResult predict(
            Trip trip, TrainDataProvider provider, OffsetDateTime now, double fogForecast, long samplingSeed) {
        Objects.requireNonNull(provider, "provider");
        Set<String> requested = Set.of(trip.firstLegTrain().number(), trip.secondLegTrain().number());
        return predict(trip, provider.readingsReportedUpTo(now, requested), now, fogForecast, samplingSeed);
    }

    public RiskResult predict(
            Trip trip, List<Reading> readings, OffsetDateTime now, double fogForecast, long samplingSeed) {
        Objects.requireNonNull(trip, "trip");
        Objects.requireNonNull(readings, "readings");
        Objects.requireNonNull(now, "now");
        validateForecast(fogForecast);
        List<String> errors = timetable.validateTrip(trip);
        if (!errors.isEmpty()) {
            throw new IllegalArgumentException("Invalid trip:\n - " + String.join("\n - ", errors));
        }

        List<Reading> visible = readings.stream()
                .filter(reading -> !reading.reportedAt().isAfter(now))
                .filter(reading -> !reading.observedAt().isAfter(now))
                .filter(reading -> isTripTrain(reading.trainNumber(), trip))
                .toList();
        PredictionPlan first = plan(trip.firstLegTrain(), trip.junctionStationCode(), trip.junctionDate(),
                true, visible);
        PredictionPlan second = plan(trip.secondLegTrain(), trip.junctionStationCode(), trip.junctionDate(),
                false, visible);

        KnownEvent knownArrival = knownJunctionEvent(trip.firstLegTrain(), trip.junctionStationCode(),
                trip.junctionDate(), true, visible, now);
        KnownEvent knownDeparture = knownJunctionEvent(trip.secondLegTrain(), trip.junctionStationCode(),
                trip.junctionDate(), false, visible, now);
        long freshAge = freshestAge(visible, now);

        if (knownArrival != null && knownDeparture != null) {
            double margin = minutesBetween(knownArrival.at(), knownDeparture.at())
                    - trip.platformChangeUsualMinutes();
            boolean missed = margin < 0.0;
            return new RiskResult(missed ? 1.0 : 0.0,
                    knownArrival.at(), knownArrival.at(), knownArrival.at(), knownDeparture.at(),
                    freshAge, Confidence.HIGH,
                    "Both junction events have been reported; the result uses the usual platform-change time",
                    true);
        }

        Random random = new Random(samplingSeed);
        double[] arrivalDelays = new double[FUTURE_COUNT];
        double totalDepartureDelay = 0.0;
        int missedCount = 0;
        double connectionGapMinutes = minutesBetween(first.targetTime(), second.targetTime());
        for (int future = 0; future < FUTURE_COUNT; future++) {
            double arrivalDelay = knownArrival == null ? sampleTargetDelay(first, fogForecast, random)
                    : knownArrival.delayMinutes();
            double departureDelay = knownDeparture == null ? sampleTargetDelay(second, fogForecast, random)
                    : knownDeparture.delayMinutes();
            double transferMinutes = samplePlatformChange(trip, random);
            arrivalDelays[future] = arrivalDelay;
            totalDepartureDelay += departureDelay;
            double margin = connectionGapMinutes + departureDelay - arrivalDelay - transferMinutes;
            if (margin < 0.0) {
                missedCount++;
            }
        }

        java.util.Arrays.sort(arrivalDelays);
        double averageDepartureDelay = totalDepartureDelay / FUTURE_COUNT;
        long worstAge = oldestTrainAge(visible, trip, now);
        Confidence confidence = confidence(worstAge, first, second);
        String reason = reasonFor(first, now);
        return new RiskResult(missedCount / (double) FUTURE_COUNT,
                plusMinutes(first.targetTime(), arrivalDelays[percentileIndex(0.10)]),
                plusMinutes(first.targetTime(), arrivalDelays[percentileIndex(0.50)]),
                plusMinutes(first.targetTime(), arrivalDelays[percentileIndex(0.90)]),
                plusMinutes(second.targetTime(), averageDepartureDelay), freshAge,
                confidence, reason, false);
    }

    private PredictionPlan plan(
            Train train, String junction, LocalDate junctionDate, boolean arrivalTarget,
            List<Reading> visible) {
        int targetIndex = indexOf(train, junction);
        if (targetIndex < 0) {
            throw new IllegalArgumentException("Train " + train.number() + " has no junction stop " + junction);
        }
        Stop targetStop = train.stops().get(targetIndex);
        LocalDate originDate = Timetable.originDateForJunction(train, junction, junctionDate);
        OffsetDateTime targetTime = Timetable.scheduledAt(train, targetStop, originDate, !arrivalTarget);
        Reading latest = latestReading(train, visible);
        int startIndex = latest == null ? 0 : indexOf(train, latest.stationCode());
        if (startIndex < 0) {
            startIndex = 0;
            latest = null;
        }

        List<SectionStep> sections = new ArrayList<>();
        int lastSection = Math.min(targetIndex, train.stops().size() - 1);
        for (int index = startIndex; index < lastSection; index++) {
            Stop from = train.stops().get(index);
            Stop to = train.stops().get(index + 1);
            OffsetDateTime sectionStart = Timetable.scheduledAt(train, from, originDate, true);
            OffsetDateTime sectionEnd = Timetable.scheduledAt(train, to, originDate, false);
            double minutes = minutesBetween(sectionStart, sectionEnd);
            if (minutes > 0.0) {
                sections.add(new SectionStep(sectionStart.toLocalTime(), minutes));
            }
        }

        double startSectionMinutes = sections.isEmpty()
                ? firstSectionMinutes(train, targetIndex, originDate)
                : sections.getFirst().minutes();
        LocalTime startTime = Timetable.scheduledAt(train, train.stops().getFirst(), originDate, true).toLocalTime();
        double observedDelay = latest == null ? Double.NaN : latest.delayMinutes();

        return new PredictionPlan(train.number(), targetTime, startTime, startSectionMinutes,
                observedDelay, latest, List.copyOf(sections));
    }

    private double sampleTargetDelay(PredictionPlan plan, double forecast, Random random) {
        double delay = Double.isNaN(plan.observedDelay())
                ? history.sampleStartDelay(plan.startTime(), forecast, plan.startSectionMinutes(), random)
                : plan.observedDelay();
        for (SectionStep section : plan.sections()) {
            double change = history.sampleSectionChange(section.startTime(), forecast, section.minutes(), random);
            double minimumPossibleDelay = Math.max(0.0, delay - Math.max(0.0, section.minutes()
                    - MINIMUM_MOVING_NANOS / NANOS_PER_MINUTE));
            delay = Math.max(minimumPossibleDelay, Math.max(0.0, delay + change));
        }
        return delay;
    }

    private KnownEvent knownJunctionEvent(
            Train train, String junction, LocalDate junctionDate, boolean arrival,
            List<Reading> readings, OffsetDateTime now) {
        Reading atJunction = readings.stream()
                .filter(reading -> reading.trainNumber().equals(train.number()))
                .filter(reading -> reading.stationCode().equals(junction))
                .max(Comparator.comparing(Reading::observedAt).thenComparingInt(Reading::sequence))
                .orElse(null);
        if (atJunction == null) {
            return null;
        }
        Stop stop = train.stops().get(indexOf(train, junction));
        LocalDate originDate = Timetable.originDateForJunction(train, junction, junctionDate);
        OffsetDateTime scheduled = Timetable.scheduledAt(train, stop, originDate, !arrival);
        OffsetDateTime actual = plusMinutes(scheduled, atJunction.delayMinutes());
        // The simulator carries the same delay through a stop, so a DDU arrival reading also
        // identifies the planned DDU departure once that departure time has passed.
        if (actual.isAfter(now)) {
            return null;
        }
        return new KnownEvent(actual, atJunction.delayMinutes());
    }

    private static Reading latestReading(Train train, List<Reading> readings) {
        return readings.stream()
                .filter(reading -> reading.trainNumber().equals(train.number()))
                .filter(reading -> indexOf(train, reading.stationCode()) >= 0)
                .max(Comparator.comparing(Reading::observedAt).thenComparingInt(Reading::sequence))
                .orElse(null);
    }

    private static long freshestAge(List<Reading> readings, OffsetDateTime now) {
        return readings.stream().mapToLong(reading -> Duration.between(reading.observedAt(), now).toMinutes())
                .min().orElse(-1L);
    }

    private static long oldestTrainAge(List<Reading> readings, Trip trip, OffsetDateTime now) {
        long firstAge = ageOfLatest(readings, trip.firstLegTrain().number(), now);
        long secondAge = ageOfLatest(readings, trip.secondLegTrain().number(), now);
        if (firstAge < 0L) {
            return secondAge;
        }
        if (secondAge < 0L) {
            return firstAge;
        }
        return Math.max(firstAge, secondAge);
    }

    private static long ageOfLatest(List<Reading> readings, String train, OffsetDateTime now) {
        return readings.stream().filter(reading -> reading.trainNumber().equals(train))
                .max(Comparator.comparing(Reading::observedAt).thenComparingInt(Reading::sequence))
                .map(reading -> Duration.between(reading.observedAt(), now).toMinutes()).orElse(-1L);
    }

    private static Confidence confidence(long age, PredictionPlan first, PredictionPlan second) {
        if (age < 0 || age > 180) {
            return Confidence.LOW;
        }
        if (age > 60 || first.latestReading() == null || second.latestReading() == null) {
            return Confidence.MEDIUM;
        }
        return Confidence.HIGH;
    }

    private static String reasonFor(PredictionPlan first, OffsetDateTime now) {
        Reading latest = first.latestReading();
        if (latest == null) {
            return "No useful update for " + first.trainNumber() + " yet; the origin delay is estimated from history";
        }
        long age = Duration.between(latest.observedAt(), now).toMinutes();
        return "Last update is " + age + " minutes old and train " + first.trainNumber()
                + " was " + Math.round(latest.delayMinutes()) + " minutes late";
    }

    private static double firstSectionMinutes(Train train, int targetIndex, LocalDate originDate) {
        if (train.stops().size() < 2 || targetIndex == 0) {
            return 1.0;
        }
        Stop origin = train.stops().getFirst();
        Stop next = train.stops().get(1);
        return Math.max(1.0, minutesBetween(Timetable.scheduledAt(train, origin, originDate, true),
                Timetable.scheduledAt(train, next, originDate, false)));
    }

    private static int indexOf(Train train, String code) {
        for (int index = 0; index < train.stops().size(); index++) {
            if (train.stops().get(index).stationCode().equals(code)) {
                return index;
            }
        }
        return -1;
    }

    private static double samplePlatformChange(Trip trip, Random random) {
        double minimum = trip.platformChangeMinMinutes();
        double mode = trip.platformChangeUsualMinutes();
        double maximum = trip.platformChangeMaxMinutes();
        if (minimum == maximum) {
            return minimum;
        }
        double unit = random.nextDouble();
        double split = (mode - minimum) / (maximum - minimum);
        if (unit < split) {
            return minimum + Math.sqrt(unit * (maximum - minimum) * (mode - minimum));
        }
        return maximum - Math.sqrt((1.0 - unit) * (maximum - minimum) * (maximum - mode));
    }

    private static int percentileIndex(double percentile) {
        return Math.max(0, (int) Math.ceil(percentile * FUTURE_COUNT) - 1);
    }

    private static OffsetDateTime plusMinutes(OffsetDateTime time, double minutes) {
        long nanos = Math.max(0L, Math.round(minutes * NANOS_PER_MINUTE));
        return time.plusNanos(nanos);
    }

    private static double minutesBetween(OffsetDateTime from, OffsetDateTime to) {
        return Duration.between(from, to).toNanos() / NANOS_PER_MINUTE;
    }

    private static void validateForecast(double forecast) {
        if (!Double.isFinite(forecast) || forecast < 0.0 || forecast > 1.0) {
            throw new IllegalArgumentException("Fog forecast must be between 0.0 and 1.0");
        }
    }

    private static boolean isTripTrain(String trainNumber, Trip trip) {
        return trainNumber.equals(trip.firstLegTrain().number())
                || trainNumber.equals(trip.secondLegTrain().number());
    }

    private record SectionStep(LocalTime startTime, double minutes) {
    }

    private record PredictionPlan(
            String trainNumber,
            OffsetDateTime targetTime,
            LocalTime startTime,
            double startSectionMinutes,
            double observedDelay,
            Reading latestReading,
            List<SectionStep> sections) {
    }

    private record KnownEvent(OffsetDateTime at, double delayMinutes) {
    }
}
