package com.fogmode.core.predictor;

import com.fogmode.core.DelayBands;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Random;

/** Passenger-side empirical samples; it contains no simulator truth or seeds. */
public final class DelayHistory {
    private static final String RESOURCE = "/history/section-delay-history.csv";
    private static final int MINIMUM_GROUP_SAMPLES = 30;

    private final Map<Group, List<Double>> samples;
    private final Map<String, List<Double>> byKind;

    private DelayHistory(Map<Group, List<Double>> samples, Map<String, List<Double>> byKind) {
        this.samples = Map.copyOf(samples);
        this.byKind = Map.copyOf(byKind);
    }

    public static DelayHistory loadDefault() {
        try (InputStream stream = DelayHistory.class.getResourceAsStream(RESOURCE)) {
            if (stream == null) {
                throw new IllegalStateException("Delay history resource not found: " + RESOURCE);
            }
            return load(stream);
        } catch (IOException exception) {
            throw new IllegalStateException("Could not read delay history resource " + RESOURCE, exception);
        }
    }

    public static DelayHistory load(InputStream stream) throws IOException {
        Objects.requireNonNull(stream, "stream");
        Map<Group, List<Double>> grouped = new HashMap<>();
        Map<String, List<Double>> all = new HashMap<>();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            String line = reader.readLine();
            if (!"kind,timeBand,forecastBand,lengthBand,delayChangeMinutes".equals(line)) {
                throw new IllegalArgumentException("Unexpected delay history header: " + line);
            }
            int lineNumber = 1;
            while ((line = reader.readLine()) != null) {
                lineNumber++;
                if (line.isBlank()) {
                    continue;
                }
                String[] fields = line.split(",", -1);
                if (fields.length != 5) {
                    throw new IllegalArgumentException("Invalid delay history row " + lineNumber + ": expected 5 fields");
                }
                double value;
                try {
                    value = Double.parseDouble(fields[4]);
                } catch (NumberFormatException exception) {
                    throw new IllegalArgumentException("Invalid delay value on history row " + lineNumber, exception);
                }
                if (!Double.isFinite(value)) {
                    throw new IllegalArgumentException("Non-finite delay value on history row " + lineNumber);
                }
                Group group = new Group(fields[0], fields[1], fields[2], fields[3]);
                grouped.computeIfAbsent(group, ignored -> new ArrayList<>()).add(value);
                all.computeIfAbsent(group.kind(), ignored -> new ArrayList<>()).add(value);
            }
        }
        if (grouped.isEmpty()) {
            throw new IllegalArgumentException("Delay history contains no samples");
        }
        return new DelayHistory(immutableLists(grouped), immutableLists(all));
    }

    public int sampleCount() {
        return byKind.values().stream().mapToInt(List::size).sum();
    }

    public int sampleCount(String kind) {
        return byKind.getOrDefault(kind, List.of()).size();
    }

    public double sampleSectionChange(LocalTime time, double fogForecast, double sectionMinutes, Random random) {
        return sample("SECTION", time, fogForecast, sectionMinutes, random);
    }

    public double sampleStartDelay(LocalTime originTime, double fogForecast, double firstSectionMinutes, Random random) {
        return Math.max(0.0, sample("START", originTime, fogForecast, firstSectionMinutes, random));
    }

    private double sample(String kind, LocalTime time, double forecast, double lengthMinutes, Random random) {
        Objects.requireNonNull(random, "random");
        String timeBand = DelayBands.time(time);
        String forecastBand = DelayBands.forecast(forecast);
        String lengthBand = DelayBands.sectionLength(lengthMinutes);
        List<Double> values = fallbackSamples(kind, timeBand, forecastBand, lengthBand);
        if (values.isEmpty()) {
            throw new IllegalStateException("Delay history has no samples for " + kind);
        }
        return values.get(random.nextInt(values.size()));
    }

    private List<Double> fallbackSamples(String kind, String time, String forecast, String length) {
        List<Double> exact = samples.getOrDefault(new Group(kind, time, forecast, length), List.of());
        if (exact.size() >= MINIMUM_GROUP_SAMPLES) {
            return exact;
        }

        List<Double> sameTimeAndForecast = collect(kind, time, forecast, null);
        if (sameTimeAndForecast.size() >= MINIMUM_GROUP_SAMPLES) {
            return sameTimeAndForecast;
        }

        List<Double> sameTime = collect(kind, time, null, null);
        if (sameTime.size() >= MINIMUM_GROUP_SAMPLES) {
            return sameTime;
        }
        return byKind.getOrDefault(kind, List.of());
    }

    private List<Double> collect(String kind, String time, String forecast, String length) {
        List<Double> values = new ArrayList<>();
        samples.entrySet().stream()
                .sorted(Map.Entry.comparingByKey(
                        java.util.Comparator.comparing(Group::kind)
                                .thenComparing(Group::timeBand)
                                .thenComparing(Group::forecastBand)
                                .thenComparing(Group::lengthBand)))
                .forEach(entry -> {
            Group group = entry.getKey();
            if (group.kind().equals(kind)
                    && (time == null || group.timeBand().equals(time))
                    && (forecast == null || group.forecastBand().equals(forecast))
                    && (length == null || group.lengthBand().equals(length))) {
                values.addAll(entry.getValue());
            }
        });
        return values;
    }

    private static <K> Map<K, List<Double>> immutableLists(Map<K, List<Double>> source) {
        Map<K, List<Double>> result = new HashMap<>();
        source.forEach((key, values) -> result.put(key, List.copyOf(values)));
        return Map.copyOf(result);
    }

    private record Group(String kind, String timeBand, String forecastBand, String lengthBand) {
    }
}
