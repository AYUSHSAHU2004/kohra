package com.fogmode.core.readings;

/** A single control for the amount of loss, staleness and rounding in mock data. */
public record DataQuality(double gapLevel) {
    public DataQuality {
        if (!Double.isFinite(gapLevel) || gapLevel < 0.0 || gapLevel > 1.0) {
            throw new IllegalArgumentException("Gap level must be between 0.0 and 1.0");
        }
    }
}
