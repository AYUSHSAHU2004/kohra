package com.fogmode.core.simulator;

import java.util.Random;

/** Makes a forecast value available to the passenger side without exposing truth to the predictor. */
public final class FogForecastEstimator {
    private static final double ERROR_STANDARD_DEVIATION = 0.14;

    private FogForecastEstimator() {
    }

    public static double noisyForecast(FogLevel realLevel, long forecastSeed) {
        double error = new Random(forecastSeed).nextGaussian() * ERROR_STANDARD_DEVIATION;
        return Math.clamp(realLevel.value() + error, 0.0, 1.0);
    }
}
