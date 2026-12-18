package com.fogmode.core.alerts;

import com.fogmode.core.predictor.BackupRisk;
import com.fogmode.core.predictor.Confidence;
import com.fogmode.core.predictor.RiskResult;
import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AlertPolicyTest {
    private static final OffsetDateTime BASE = OffsetDateTime.of(2026, 12, 19, 0, 0, 0, 0,
            ZoneOffset.ofHoursMinutes(5, 30));
    private final AlertPolicy policy = new AlertPolicy();

    @Test
    void approvedThresholdsAreConfigured() {
        assertEquals(0.40, AlertPolicy.WARNING_THRESHOLD);
        assertEquals(0.85, AlertPolicy.URGENT_THRESHOLD);
        assertEquals(0.25, AlertPolicy.RECOVERY_THRESHOLD);
        assertEquals(20, AlertPolicy.MINIMUM_ALERT_GAP_MINUTES);
    }

    @Test
    void riskBouncingBetweenFiftyFiveAndSixtyFiveEmitsOneWarning() {
        AlertStatus status = AlertStatus.ON_TRACK;
        List<Alert> history = new java.util.ArrayList<>();
        int alerts = 0;
        double[] risks = {0.55, 0.61, 0.65, 0.55, 0.64, 0.59, 0.63};
        for (int step = 0; step < risks.length; step++) {
            OffsetDateTime now = BASE.plusMinutes(step * 30L);
            AlertDecision decision = policy.evaluate(status, history,
                    risk(risks[step], Confidence.HIGH, 3, false), context(now, step, 180));
            status = decision.status();
            if (decision.alert().isPresent()) {
                history.add(decision.alert().orElseThrow());
                alerts++;
            }
        }
        assertEquals(1, alerts);
        assertEquals(AlertStatus.AT_RISK, status);
    }

    @Test
    void warningStartsAtFortyPercentAndRecoveryRequiresBelowTwentyFive() {
        AlertDecision belowWarning = policy.evaluate(AlertStatus.ON_TRACK, List.of(),
                risk(0.39, Confidence.HIGH, 3, false), context(BASE, 1, 180));
        AlertDecision atWarning = policy.evaluate(AlertStatus.ON_TRACK, List.of(),
                risk(0.40, Confidence.HIGH, 3, false), context(BASE, 2, 180));
        Alert warning = atWarning.alert().orElseThrow();
        AlertDecision atRecovery = policy.evaluate(AlertStatus.AT_RISK, List.of(warning),
                risk(0.25, Confidence.HIGH, 3, false), context(BASE.plusMinutes(21), 3, 180));
        AlertDecision belowRecovery = policy.evaluate(AlertStatus.AT_RISK, List.of(warning),
                risk(0.24, Confidence.HIGH, 3, false), context(BASE.plusMinutes(21), 4, 180));

        assertTrue(belowWarning.alert().isEmpty());
        assertEquals(AlertType.WARNING, warning.type());
        assertTrue(atRecovery.alert().isEmpty(), "25% is not below the recovery threshold");
        assertEquals(AlertType.RECOVERY, belowRecovery.alert().orElseThrow().type());
    }

    @Test
    void urgentAlertIgnoresTwentyMinuteCooldown() {
        Alert warning = alert(AlertType.WARNING, AlertStatus.AT_RISK, 0, BASE);
        AlertDecision urgent = policy.evaluate(AlertStatus.AT_RISK, List.of(warning),
                risk(0.90, Confidence.HIGH, 3, false), context(BASE.plusMinutes(1), 1, 180));

        assertEquals(AlertStatus.URGENT, urgent.status());
        assertEquals(AlertType.URGENT, urgent.alert().orElseThrow().type());
    }

    @Test
    void recoveryMessageOnlyFollowsAnEarlierWarning() {
        AlertDecision noPriorWarning = policy.evaluate(AlertStatus.ON_TRACK, List.of(),
                risk(0.20, Confidence.HIGH, 3, false), context(BASE, 1, 180));
        Alert warning = alert(AlertType.WARNING, AlertStatus.AT_RISK, 0, BASE.minusHours(1));
        AlertDecision afterWarning = policy.evaluate(AlertStatus.AT_RISK, List.of(warning),
                risk(0.20, Confidence.HIGH, 3, false), context(BASE, 1, 180));

        assertTrue(noPriorWarning.alert().isEmpty());
        Alert recovery = afterWarning.alert().orElseThrow();
        assertEquals(AlertType.RECOVERY, recovery.type());
        assertTrue(recovery.message().startsWith("You're fine again"));
    }

    @Test
    void nonUrgentAlertsRespectTheTwentyMinuteSpacing() {
        Alert warning = alert(AlertType.WARNING, AlertStatus.AT_RISK, 0, BASE);
        AlertDecision tooSoon = policy.evaluate(AlertStatus.AT_RISK, List.of(warning),
                risk(0.20, Confidence.HIGH, 3, false), context(BASE.plusMinutes(10), 1, 180));
        AlertDecision spaced = policy.evaluate(AlertStatus.AT_RISK, List.of(warning),
                risk(0.20, Confidence.HIGH, 3, false), context(BASE.plusMinutes(21), 2, 180));

        assertTrue(tooSoon.alert().isEmpty());
        assertEquals(AlertType.RECOVERY, spaced.alert().orElseThrow().type());
    }

    @Test
    void lowConfidenceWaitsForTwoUsefulReadingsExceptWhenConnectionIsClose() {
        AlertDecision wait = policy.evaluate(AlertStatus.ON_TRACK, List.of(),
                risk(0.70, Confidence.LOW, 1, false), context(BASE, 1, 90));
        AlertDecision confirm = policy.evaluate(AlertStatus.AT_RISK, List.of(),
                risk(0.70, Confidence.LOW, 2, false), context(BASE.plusMinutes(1), 2, 90));
        AlertDecision shortTime = policy.evaluate(AlertStatus.ON_TRACK, List.of(),
                risk(0.70, Confidence.LOW, 1, false), context(BASE.plusMinutes(2), 3, 55));

        assertTrue(wait.alert().isEmpty());
        assertEquals(AlertType.WARNING, confirm.alert().orElseThrow().type());
        assertEquals(AlertType.WARNING, shortTime.alert().orElseThrow().type());

        AlertDecision disagrees = policy.evaluate(AlertStatus.AT_RISK, List.of(),
                risk(0.39, Confidence.LOW, 2, false), context(BASE.plusMinutes(3), 4, 90));
        assertTrue(disagrees.alert().isEmpty(), "second update below warning risk should not confirm it");
    }

    @Test
    void sameRunTypeAndStepCannotCreateTheSameAlertTwice() {
        AlertDecision first = policy.evaluate(AlertStatus.ON_TRACK, List.of(),
                risk(0.70, Confidence.HIGH, 3, false), context(BASE, 4, 90));
        Alert created = first.alert().orElseThrow();
        AlertDecision repeated = policy.evaluate(AlertStatus.AT_RISK, List.of(created),
                risk(0.70, Confidence.HIGH, 3, false), context(BASE, 4, 90));

        assertTrue(repeated.alert().isEmpty());
        assertEquals("run-a#WARNING#4", created.id());
    }

    @Test
    void messagesIncludeRequiredRiskReasonBackupAndCaveats() {
        AlertDecision warning = policy.evaluate(AlertStatus.ON_TRACK, List.of(),
                risk(0.70, Confidence.HIGH, 3, false),
                new AlertContext("run-a", 3, "12306", BASE.plusMinutes(90), BASE,
                        recommendation(0.83, false)));
        String message = warning.alert().orElseThrow().message();

        assertTrue(message.contains("70%"));
        assertTrue(message.contains("Last update"));
        assertTrue(message.contains("12310 Rajendra Nagar"));
        assertTrue(message.contains("02:00 IST"));
        assertTrue(message.contains("Latest data is 18 minutes old"));
        assertTrue(message.contains("Seat availability not checked"));
        assertTrue(message.contains("Simulated data"));
    }

    @Test
    void missingBackupIsExplainedWithoutInventingAService() {
        AlertDecision warning = policy.evaluate(AlertStatus.ON_TRACK, List.of(),
                risk(0.70, Confidence.HIGH, 3, false),
                new AlertContext("run-a", 3, "12306", BASE.plusMinutes(90), BASE,
                        new BackupRecommendation(Optional.empty(), false)));

        assertTrue(warning.alert().orElseThrow().message().contains("No later backup trains are scheduled"));
    }

    @Test
    void backupRecommendationChoosesFirstLikelyServiceOrBestUncertainOne() {
        var trains = new com.fogmode.core.TimetableLoader().load();
        var first = new BackupRisk(trains.train("12310").orElseThrow(), BASE.plusHours(2), BASE.plusHours(2), 0.72);
        var second = new BackupRisk(trains.train("12394").orElseThrow(), BASE.plusHours(3), BASE.plusHours(3), 0.84);
        var third = new BackupRisk(trains.train("12392").orElseThrow(), BASE.plusHours(4), BASE.plusHours(4), 0.96);

        BackupRecommendation likely = BackupRecommendation.choose(List.of(first, second, third));
        BackupRecommendation uncertain = BackupRecommendation.choose(List.of(first,
                new BackupRisk(second.train(), second.scheduledDeparture(), second.expectedDeparture(), 0.79)));

        assertEquals("12394", likely.selected().orElseThrow().train().number());
        assertFalse(likely.uncertain());
        assertEquals("12394", uncertain.selected().orElseThrow().train().number());
        assertTrue(uncertain.uncertain());
        assertTrue(BackupRecommendation.choose(List.of()).selected().isEmpty());
    }

    @Test
    void definiteMissAndConnectionAreTerminalStatuses() {
        AlertDecision missed = policy.evaluate(AlertStatus.AT_RISK, List.of(),
                risk(1.0, Confidence.HIGH, 4, true), context(BASE, 1, 0));
        AlertDecision connected = policy.evaluate(AlertStatus.ON_TRACK, List.of(),
                risk(0.0, Confidence.HIGH, 4, true), context(BASE, 2, 0));
        Alert warning = alert(AlertType.WARNING, AlertStatus.AT_RISK, 0, BASE.minusHours(1));
        AlertDecision missedAfterWarning = policy.evaluate(AlertStatus.AT_RISK, List.of(warning),
                risk(1.0, Confidence.HIGH, 4, true), context(BASE, 3, 0));
        AlertDecision connectedAfterWarning = policy.evaluate(AlertStatus.AT_RISK, List.of(warning),
                risk(0.0, Confidence.HIGH, 4, true), context(BASE, 4, 0));

        assertEquals(AlertStatus.MISSED, missed.status());
        assertTrue(missed.alert().isEmpty(), "missed result should remain app-only without an earlier warning");
        assertEquals(AlertStatus.CONNECTED, connected.status());
        assertTrue(connected.alert().isEmpty(), "connected result should remain app-only without an earlier warning");
        assertEquals(AlertType.MISSED, missedAfterWarning.alert().orElseThrow().type());
        assertEquals(AlertType.CONNECTED, connectedAfterWarning.alert().orElseThrow().type());
    }

    @Test
    void terminalEmailRequiresWarningBeforeTheConnectingTrainDeparture() {
        Alert warningAfterDeparture = alert(AlertType.WARNING, AlertStatus.AT_RISK, 0, BASE.plusHours(3));
        AlertDecision missed = policy.evaluate(AlertStatus.AT_RISK, List.of(warningAfterDeparture),
                risk(1.0, Confidence.HIGH, 4, true), context(BASE.plusHours(4), 1, 0));

        assertEquals(AlertStatus.MISSED, missed.status());
        assertTrue(missed.alert().isEmpty());
    }

    private static AlertContext context(OffsetDateTime now, int step, int minutesToDeparture) {
        return new AlertContext("run-a", step, "12306", now.plusMinutes(minutesToDeparture), now,
                recommendation(0.9, false));
    }

    private static BackupRecommendation recommendation(double chance, boolean uncertain) {
        var train = new com.fogmode.core.TimetableLoader().load().train("12310").orElseThrow();
        return new BackupRecommendation(Optional.of(new BackupRisk(train, BASE.plusHours(2),
                BASE.plusHours(2).plusMinutes(20), chance)), uncertain);
    }

    private static RiskResult risk(double probability, Confidence confidence, int readings, boolean definite) {
        return new RiskResult(probability, BASE.plusHours(1), BASE.plusHours(1), BASE.plusHours(1),
                BASE.plusHours(2), 18L, readings, confidence, "Last update is 18 minutes old", definite);
    }

    private static Alert alert(AlertType type, AlertStatus status, int step, OffsetDateTime at) {
        return new Alert(AlertPolicy.alertId("run-a", type, step), "run-a", type, step, at, status, "test alert");
    }
}
