package com.fogmode.core.alerts;

import java.time.OffsetDateTime;
import java.util.Objects;

public record Alert(
        String id,
        String runId,
        AlertType type,
        int step,
        OffsetDateTime createdAt,
        AlertStatus status,
        String message) {
    public Alert {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(runId, "runId");
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(createdAt, "createdAt");
        Objects.requireNonNull(status, "status");
        Objects.requireNonNull(message, "message");
    }
}
