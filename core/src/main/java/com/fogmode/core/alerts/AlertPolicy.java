package com.fogmode.core.alerts;

import com.fogmode.core.predictor.BackupRisk;
import com.fogmode.core.predictor.RiskResult;

import java.time.Duration;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/** Pure status and alert decision logic; all state arrives as method arguments. */
public final class AlertPolicy {
    public static final double WARNING_THRESHOLD = 0.40;
    public static final double URGENT_THRESHOLD = 0.85;
    public static final double RECOVERY_THRESHOLD = 0.25;
    public static final int MINIMUM_ALERT_GAP_MINUTES = 20;
    public static final int LOW_CONFIDENCE_CONFIRMATION_MINUTES = 60;

    private static final DateTimeFormatter TRAIN_TIME = DateTimeFormatter.ofPattern("HH:mm");

    public AlertDecision evaluate(
            AlertStatus previousStatus,
            List<Alert> alertHistory,
            RiskResult risk,
            AlertContext context) {
        Objects.requireNonNull(previousStatus, "previousStatus");
        Objects.requireNonNull(alertHistory, "alertHistory");
        Objects.requireNonNull(risk, "risk");
        Objects.requireNonNull(context, "context");

        AlertStatus nextStatus = nextStatus(previousStatus, risk);
        Optional<AlertType> wanted = alertType(previousStatus, nextStatus, alertHistory, risk);
        if (wanted.isEmpty()) {
            return new AlertDecision(nextStatus, Optional.empty());
        }

        AlertType type = wanted.orElseThrow();
        String id = alertId(context.runId(), type, context.step());
        if (alertHistory.stream().anyMatch(alert -> alert.id().equals(id))) {
            return new AlertDecision(nextStatus, Optional.empty());
        }
        if (needsSecondReading(type, risk, context)) {
            return new AlertDecision(nextStatus, Optional.empty());
        }
        if (!bypassesCooldown(type) && isInCooldown(alertHistory, context)) {
            return new AlertDecision(nextStatus, Optional.empty());
        }

        String message = message(type, risk, context);
        return new AlertDecision(nextStatus, Optional.of(new Alert(id, context.runId(), type,
                context.step(), context.now(), nextStatus, message)));
    }

    public static String alertId(String runId, AlertType type, int step) {
        return runId + "#" + type.name() + "#" + step;
    }

    private static boolean bypassesCooldown(AlertType type) {
        return type == AlertType.URGENT;
    }

    private static AlertStatus nextStatus(AlertStatus previous, RiskResult risk) {
        if (previous == AlertStatus.MISSED || previous == AlertStatus.CONNECTED) {
            return previous;
        }
        if (risk.definite()) {
            return risk.missProbability() >= 1.0 ? AlertStatus.MISSED : AlertStatus.CONNECTED;
        }
        if (risk.missProbability() < RECOVERY_THRESHOLD) {
            return AlertStatus.ON_TRACK;
        }
        if (previous == AlertStatus.URGENT) {
            return AlertStatus.URGENT;
        }
        if (risk.missProbability() >= URGENT_THRESHOLD) {
            return AlertStatus.URGENT;
        }
        if (risk.missProbability() >= WARNING_THRESHOLD || previous == AlertStatus.AT_RISK) {
            return AlertStatus.AT_RISK;
        }
        return AlertStatus.ON_TRACK;
    }

    private static Optional<AlertType> alertType(
            AlertStatus previous, AlertStatus next, List<Alert> history, RiskResult risk) {
        if (next == AlertStatus.MISSED && hasWarningBefore(history, risk.expectedLeg2Departure())
                && !hasActiveType(history, AlertType.MISSED)) {
            return Optional.of(AlertType.MISSED);
        }
        if (next == AlertStatus.CONNECTED && hasWarningBefore(history, risk.expectedLeg2Departure())
                && !hasActiveType(history, AlertType.CONNECTED)) {
            return Optional.of(AlertType.CONNECTED);
        }
        if (next == AlertStatus.URGENT && !hasActiveType(history, AlertType.URGENT)) {
            return Optional.of(AlertType.URGENT);
        }
        if (next == AlertStatus.AT_RISK && risk.missProbability() >= WARNING_THRESHOLD
                && !hasActiveWarning(history)) {
            return Optional.of(AlertType.WARNING);
        }
        if (next == AlertStatus.ON_TRACK && risk.missProbability() < RECOVERY_THRESHOLD
                && hasActiveWarning(history)
                && (previous == AlertStatus.AT_RISK || previous == AlertStatus.URGENT || previous == AlertStatus.ON_TRACK)) {
            return Optional.of(AlertType.RECOVERY);
        }
        return Optional.empty();
    }

    private static boolean needsSecondReading(AlertType type, RiskResult risk, AlertContext context) {
        if (risk.confidence() != com.fogmode.core.predictor.Confidence.LOW
                || risk.usefulReadingCount() >= 2) {
            return false;
        }
        long minutesRemaining = Duration.between(context.now(), context.scheduledConnectionDeparture()).toMinutes();
        return minutesRemaining >= LOW_CONFIDENCE_CONFIRMATION_MINUTES;
    }

    private static boolean isInCooldown(List<Alert> history, AlertContext context) {
        Optional<Alert> last = history.stream().max(Comparator.comparing(Alert::createdAt));
        return last.map(alert -> context.now().isBefore(alert.createdAt()
                .plusMinutes(MINIMUM_ALERT_GAP_MINUTES))).orElse(false);
    }

    private static boolean hasActiveWarning(List<Alert> history) {
        return activeAlerts(history).stream().anyMatch(alert ->
                alert.type() == AlertType.WARNING || alert.type() == AlertType.URGENT);
    }

    private static boolean hasActiveType(List<Alert> history, AlertType type) {
        return activeAlerts(history).stream().anyMatch(alert -> alert.type() == type);
    }

    private static boolean hasWarningBefore(List<Alert> history, java.time.OffsetDateTime departure) {
        return history.stream()
                .filter(alert -> alert.type() == AlertType.WARNING || alert.type() == AlertType.URGENT)
                .anyMatch(alert -> alert.createdAt().isBefore(departure));
    }

    private static List<Alert> activeAlerts(List<Alert> history) {
        Optional<Alert> lastRecovery = history.stream()
                .filter(alert -> alert.type() == AlertType.RECOVERY)
                .max(Comparator.comparing(Alert::createdAt));
        if (lastRecovery.isEmpty()) {
            return history;
        }
        var recoveredAt = lastRecovery.orElseThrow().createdAt();
        return history.stream().filter(alert -> alert.createdAt().isAfter(recoveredAt)).toList();
    }

    private static String message(AlertType type, RiskResult risk, AlertContext context) {
        String prefix = switch (type) {
            case WARNING -> "Connection at risk";
            case URGENT -> "Urgent connection warning";
            case RECOVERY -> "You're fine again";
            case MISSED -> "Connection missed";
            case CONNECTED -> "Connection confirmed";
        };
        StringBuilder text = new StringBuilder(prefix).append(": ")
                .append(Math.round(risk.missProbability() * 100.0)).append("% chance of missing train ")
                .append(context.connectionTrainNumber()).append(". ")
                .append(risk.reason()).append('.');

        Optional<BackupRisk> selected = context.backup().selected();
        if (selected.isEmpty()) {
            text.append(" No later backup trains are scheduled.");
        } else {
            BackupRisk backup = selected.orElseThrow();
            text.append(context.backup().uncertain() ? " Best available backup, but uncertain: " : " Backup: ")
                    .append(backup.train().number()).append(' ').append(backup.train().name())
                    .append(" from DDU at ").append(backup.scheduledDeparture().format(TRAIN_TIME))
                    .append(" IST (expected ").append(backup.expectedDeparture().format(TRAIN_TIME))
                    .append("; catch chance ").append(Math.round(backup.catchProbability() * 100.0)).append("%).");
        }
        if (risk.lastReadingAgeMinutes() < 0) {
            text.append(" No useful train update yet.");
        } else {
            text.append(" Latest data is ").append(risk.lastReadingAgeMinutes()).append(" minutes old.");
        }
        return text.append(" Seat availability not checked. Simulated data.").toString();
    }
}
