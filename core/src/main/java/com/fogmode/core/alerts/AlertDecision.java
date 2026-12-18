package com.fogmode.core.alerts;

import java.util.Objects;
import java.util.Optional;

public record AlertDecision(AlertStatus status, Optional<Alert> alert) {
    public AlertDecision {
        Objects.requireNonNull(status, "status");
        Objects.requireNonNull(alert, "alert");
    }
}
