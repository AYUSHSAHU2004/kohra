package com.fogmode.core;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CoreSmokeTest {
    @Test
    void junitRunsInTheCoreModule() {
        assertEquals(2, Math.addExact(1, 1));
    }
}
