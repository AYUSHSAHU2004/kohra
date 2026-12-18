package com.fogmode.core;

import java.time.LocalTime;

/** Shared categorical bands used when generating and sampling delay history. */
public final class DelayBands {
    private DelayBands() {
    }

    public static String time(LocalTime time) {
        int hour = time.getHour();
        if (hour >= 22 || hour < 4) {
            return "NIGHT";
        }
        if (hour < 10) {
            return "DAWN";
        }
        if (hour < 16) {
            return "DAY";
        }
        return "EVENING";
    }

    public static String forecast(double level) {
        if (!Double.isFinite(level) || level < 0.0 || level > 1.0) {
            throw new IllegalArgumentException("Fog forecast must be between 0.0 and 1.0");
        }
        if (level < 0.25) {
            return "CLEAR";
        }
        if (level < 0.5) {
            return "LOW";
        }
        if (level < 0.75) {
            return "MODERATE";
        }
        return "DENSE";
    }

    public static String sectionLength(double minutes) {
        if (!Double.isFinite(minutes) || minutes <= 0.0) {
            throw new IllegalArgumentException("Section length must be positive and finite");
        }
        if (minutes < 60.0) {
            return "SHORT";
        }
        if (minutes < 180.0) {
            return "MEDIUM";
        }
        return "LONG";
    }
}
