package com.fogmode.core.simulator;

import java.time.LocalDate;
import java.util.List;

/**
 * Simulation assumptions are deliberately centralized here. Each value is a
 * reasonable assumption for a demo, not a measurement from real train data.
 */
final class SimulatorConfig {
    // A reasonable time-unit assumption (seconds in a minute), not measured from real data.
    static final long SECONDS_PER_MINUTE = 60L;
    // A reasonable time-unit assumption (nanoseconds in a minute), not measured from real data.
    static final long NANOS_PER_MINUTE = 60_000_000_000L;
    // A reasonable minimum interval between train movement events, not measured from real data.
    static final long MINIMUM_MOVING_MARGIN_NANOS = 1_000_000_000L;
    // A reasonable time-unit assumption (minutes in an hour), not measured from real data.
    static final double MINUTES_PER_HOUR = 60.0;
    // A reasonable time-unit assumption (hours in a day), not measured from real data.
    static final double HOURS_PER_DAY = 24.0;

    // A reasonable assumption that fog impact peaks around 06:00, not measured from real data.
    static final double FOG_PEAK_HOUR = 6.0;
    // A reasonable assumption for the width of the dawn fog peak, not measured from real data.
    static final double FOG_PEAK_WIDTH_HOURS = 4.5;
    // A reasonable assumption that another fog-prone period is centered at midnight, not measured from real data.
    static final double LATE_NIGHT_PEAK_HOUR = 0.0;
    // A reasonable assumption for late-night fog influence, not measured from real data.
    static final double LATE_NIGHT_WAVE_STRENGTH = 0.35;
    // A reasonable assumption for the width of the late-night fog period, not measured from real data.
    static final double LATE_NIGHT_WAVE_WIDTH_HOURS = 3.5;
    // A reasonable assumption that some small fog impact remains all day, not measured from real data.
    static final double FOG_CURVE_FLOOR = 0.03;

    // A reasonable background section-delay mean per running hour, not measured from real data.
    static final double CLEAR_SECTION_DELAY_MINUTES_PER_HOUR = 0.25;
    // A reasonable extra section-delay mean per running hour at maximum fog and severity, not measured from real data.
    static final double FOG_SECTION_DELAY_MINUTES_PER_HOUR = 14.0;
    // A reasonable average random recovery allowance per section in minutes, not measured from real data.
    static final double RECOVERY_MEAN_MINUTES = 0.8;
    // A reasonable cap on recovery per section in minutes, not measured from real data.
    static final double MAX_RECOVERY_MINUTES = 2.0;
    // A reasonable point where the dense-fog-only uplift begins, not measured from real data.
    static final double HEAVY_FOG_THRESHOLD = 0.6;
    // A reasonable fog-level range over which the heavy-fog uplift ramps smoothly, not measured from real data.
    static final double HEAVY_FOG_RAMP = 0.3;
    // A reasonable extra multiplier that makes section delays 3x at fog 0.9, not measured from real data.
    static final double HEAVY_FOG_EXTRA_DELAY_SCALE = 2.0;

    // A reasonable average start lateness in minutes, not measured from real data.
    static final double START_DELAY_MEAN_MINUTES = 2.0;
    // A reasonable extra start lateness in deep fog and high-risk hours, not measured from real data.
    static final double START_FOG_DELAY_MEAN_MINUTES = 1.0;
    // A reasonable low chance of an unusually late start, not measured from real data.
    static final double START_SHOCK_PROBABILITY = 0.025;
    // A reasonable average size for a rare unusually late start in minutes, not measured from real data.
    static final double START_SHOCK_MEAN_MINUTES = 12.0;

    // A reasonable base chance of a large section disruption, not measured from real data.
    static final double SECTION_SHOCK_BASE_PROBABILITY = 0.01;
    // A reasonable extra chance of a large section disruption in deep fog, not measured from real data.
    static final double SECTION_SHOCK_FOG_PROBABILITY = 0.65;
    // A reasonable minimum average size of a large section disruption in minutes, not measured from real data.
    static final double SECTION_SHOCK_BASE_MEAN_MINUTES = 3.0;
    // A reasonable extra average size of a large section disruption at maximum fog and severity, not measured from real data.
    static final double SECTION_SHOCK_FOG_MEAN_MINUTES = 60.0;

    // A reasonable one-second physical ordering margin for a very short simulated section, not measured from real data.
    static final double MINIMUM_MOVING_MARGIN_MINUTES = 1.0 / SimulatorConfig.SECONDS_PER_MINUTE;

    // A reasonable experiment size for stable demo summaries, not measured from real data.
    static final int SWEEP_SEED_COUNT = 500;
    // Reasonable requested fog points for the repeatable demo sweep, not measured from real data.
    static final List<Double> SWEEP_FOG_LEVELS = List.of(0.0, 0.3, 0.6, 0.9);
    // A reasonable first seed for the repeatable sweep, not measured from real data.
    static final int SWEEP_FIRST_SEED = 0;
    // A reasonable percentile choice for the requested upper-tail summary, not measured from real data.
    static final double SWEEP_90TH_PERCENTILE = 0.90;
    // A reasonable fixed sample journey date that permits the Friday-origin 12306 connection, not measured from real data.
    static final LocalDate DEMO_JUNCTION_DATE = LocalDate.of(2026, 12, 19);
    // A reasonable demo service selection from the confirmed timetable, not measured from real data.
    static final String DEMO_FIRST_TRAIN = "12424";
    // A reasonable demo service selection from the confirmed timetable, not measured from real data.
    static final String DEMO_SECOND_TRAIN = "12306";
    // A reasonable fixed demo boarding code from the confirmed route, not measured from real data.
    static final String DEMO_BOARDING_STATION = "NDLS";
    // A reasonable fixed demo junction code from the confirmed route, not measured from real data.
    static final String DEMO_JUNCTION_STATION = "DDU";
    // A reasonable fixed demo destination code from the confirmed route, not measured from real data.
    static final String DEMO_DESTINATION_STATION = "PNBE";
    // A reasonable demo transfer minimum from the user's confirmed trip, not measured from real data.
    static final int DEMO_TRANSFER_MIN_MINUTES = 5;
    // A reasonable demo usual transfer from the user's confirmed trip, not measured from real data.
    static final int DEMO_TRANSFER_USUAL_MINUTES = 12;
    // A reasonable demo transfer maximum from the user's confirmed trip, not measured from real data.
    static final int DEMO_TRANSFER_MAX_MINUTES = 25;

    private SimulatorConfig() {
    }
}
