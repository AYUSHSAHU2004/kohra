package com.fogmode.core.predictor;

import java.util.List;

public record PredictionAssessment(RiskResult connectionRisk, List<BackupRisk> backupRisks) {
    public PredictionAssessment {
        backupRisks = List.copyOf(backupRisks);
    }
}
