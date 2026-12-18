package com.fogmode.core.evaluation;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class AccuracyEvaluationTest {
    @Test
    void heldOutGridUsesOnlyReservedTestSeedsAndBalancesFogAndGapLevels() {
        Map<Double, Integer> fogCounts = new HashMap<>();
        Map<Double, Integer> gapCounts = new HashMap<>();
        for (int index = 0; index < AccuracyEvaluation.JOURNEY_COUNT; index++) {
            AccuracyEvaluation.TestCase testCase = AccuracyEvaluation.testCaseAt(index);
            assertEquals(AccuracyEvaluation.FIRST_TEST_SEED + index, testCase.testSeed());
            fogCounts.merge(testCase.fogLevel(), 1, Integer::sum);
            gapCounts.merge(testCase.gapLevel(), 1, Integer::sum);
        }

        assertEquals(10, fogCounts.size());
        assertEquals(6, gapCounts.size());
        assertEquals(100, fogCounts.values().stream().mapToInt(Integer::intValue).min().orElseThrow());
        assertEquals(100, fogCounts.values().stream().mapToInt(Integer::intValue).max().orElseThrow());
        assertEquals(160, gapCounts.values().stream().mapToInt(Integer::intValue).min().orElseThrow());
        assertEquals(170, gapCounts.values().stream().mapToInt(Integer::intValue).max().orElseThrow());
    }

    @Test
    void calibrationBinsUseHalfOpenRangesAndPutOneHundredPercentInLastBin() {
        assertEquals(0, AccuracyEvaluation.calibrationBin(0.0));
        assertEquals(0, AccuracyEvaluation.calibrationBin(0.099999));
        assertEquals(1, AccuracyEvaluation.calibrationBin(0.10));
        assertEquals(9, AccuracyEvaluation.calibrationBin(0.90));
        assertEquals(9, AccuracyEvaluation.calibrationBin(1.0));
        assertThrows(IllegalArgumentException.class, () -> AccuracyEvaluation.calibrationBin(1.01));
    }

    @Test
    void dataGapBandsAreExplicitAndBalancedByTheConfiguredGapLevels() {
        assertEquals("LOW", AccuracyEvaluation.gapBand(0.0));
        assertEquals("LOW", AccuracyEvaluation.gapBand(0.2));
        assertEquals("MEDIUM", AccuracyEvaluation.gapBand(0.4));
        assertEquals("MEDIUM", AccuracyEvaluation.gapBand(0.6));
        assertEquals("HIGH", AccuracyEvaluation.gapBand(0.8));
        assertEquals("HIGH", AccuracyEvaluation.gapBand(1.0));
    }
}
