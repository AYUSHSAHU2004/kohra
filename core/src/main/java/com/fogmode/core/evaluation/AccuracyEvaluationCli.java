package com.fogmode.core.evaluation;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** Runs the held-out evaluation from the project root and saves its reports. */
public final class AccuracyEvaluationCli {
    private AccuracyEvaluationCli() {
    }

    public static void main(String[] args) throws IOException {
        AccuracyEvaluation.EvaluationReport report = new AccuracyEvaluation().evaluate();
        Path outputDirectory = Path.of("evaluation");
        Files.createDirectories(outputDirectory);
        Files.writeString(outputDirectory.resolve("results.json"), report.toJson(), StandardCharsets.UTF_8);
        Files.writeString(outputDirectory.resolve("RESULTS.md"), report.toMarkdown(), StandardCharsets.UTF_8);

        System.out.println("Wrote held-out accuracy evaluation to evaluation/results.json and evaluation/RESULTS.md");
        System.out.printf("Predictor Brier %.6f | last-delay baseline %.6f | training-average baseline %.6f%n",
                report.predictorBrier(), report.delayBaselineBrier(), report.trainingBaselineBrier());
        System.out.printf("Auto-accept checks: Brier beats both=%s | calibration within 15pp=%s%n",
                report.brierBeatsBothBaselines(), report.calibrationWithinThreshold());
    }
}
