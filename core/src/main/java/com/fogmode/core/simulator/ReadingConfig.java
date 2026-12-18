package com.fogmode.core.simulator;

/** Tunable mock-feed assumptions; none are measurements from railway providers. */
final class ReadingConfig {
    // A reasonable maximum chance that an event update is lost at gap level 1, not measured from real data.
    static final double MAX_MISSING_PROBABILITY = 0.50;
    // A reasonable maximum chance to substitute an earlier update at gap level 1, not measured from real data.
    static final double MAX_OLD_REPEAT_PROBABILITY = 0.45;
    // A reasonable mean reporting delay at gap level 1, not measured from real data.
    static final double MAX_REPORT_DELAY_MEAN_MINUTES = 35.0;
    // A reasonable cap that keeps the mock feed's reports bounded for a demo, not measured from real data.
    static final double MAX_REPORT_DELAY_MINUTES = 180.0;
    // A reasonable rounding chance at gap level 1, not measured from real data.
    static final double MAX_ROUNDING_PROBABILITY = 1.0;
    // A reasonable threshold where all delays use five-minute precision, not measured from real data.
    static final double ROUNDING_FULL_GAP_LEVEL = 0.5;
    // A reasonable report precision for the mock feed, not measured from real data.
    static final double DELAY_ROUNDING_MINUTES = 5.0;

    private ReadingConfig() {
    }
}
