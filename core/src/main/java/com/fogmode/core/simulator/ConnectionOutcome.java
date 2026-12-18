package com.fogmode.core.simulator;

import java.time.OffsetDateTime;

public record ConnectionOutcome(
        boolean madeConnection,
        double marginMinutes,
        double actualPlatformChangeMinutes,
        OffsetDateTime legOneArrival,
        OffsetDateTime transferReadyAt,
        OffsetDateTime legTwoDeparture) {
}
