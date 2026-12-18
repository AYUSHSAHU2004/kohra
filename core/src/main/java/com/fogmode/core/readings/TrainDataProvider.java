package com.fogmode.core.readings;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Set;

/** Supplies only readings that have been reported by the requested simulated time. */
public interface TrainDataProvider {
    List<Reading> readingsReportedUpTo(OffsetDateTime simulatedTime, Set<String> trainNumbers);
}
