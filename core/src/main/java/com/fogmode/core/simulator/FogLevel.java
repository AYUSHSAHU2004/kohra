package com.fogmode.core.simulator;

import java.time.LocalTime;
import java.time.OffsetDateTime;

/** A normalized fog value and a smooth daily sensitivity curve. */
public record FogLevel(double value) {
    public FogLevel {
        if (!Double.isFinite(value) || value < 0.0 || value > 1.0) {
            throw new IllegalArgumentException("Fog level must be between 0.0 and 1.0");
        }
    }

    public double timeOfDaySeverity(OffsetDateTime time) {
        return timeOfDaySeverity(time.toLocalTime());
    }

    public double timeOfDaySeverity(LocalTime time) {
        double hour = time.getHour() + time.getMinute() / SimulatorConfig.MINUTES_PER_HOUR;
        double dawnDistance = circularHourDistance(hour, SimulatorConfig.FOG_PEAK_HOUR);
        double midnightDistance = circularHourDistance(hour, SimulatorConfig.LATE_NIGHT_PEAK_HOUR);

        double dawnWave = Math.exp(-0.5 * square(dawnDistance / SimulatorConfig.FOG_PEAK_WIDTH_HOURS));
        double lateNightWave = SimulatorConfig.LATE_NIGHT_WAVE_STRENGTH
                * Math.exp(-0.5 * square(midnightDistance / SimulatorConfig.LATE_NIGHT_WAVE_WIDTH_HOURS));
        return Math.min(1.0, SimulatorConfig.FOG_CURVE_FLOOR + dawnWave + lateNightWave);
    }

    private static double circularHourDistance(double hour, double center) {
        double difference = Math.abs(hour - center);
        return Math.min(difference, SimulatorConfig.HOURS_PER_DAY - difference);
    }

    private static double square(double value) {
        return value * value;
    }
}
