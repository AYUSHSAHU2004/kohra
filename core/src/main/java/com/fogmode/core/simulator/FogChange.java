package com.fogmode.core.simulator;

import java.time.OffsetDateTime;

record FogChange(OffsetDateTime atTime, FogLevel level) {
}
