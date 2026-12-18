package com.fogmode.core.alerts;

import com.fogmode.core.predictor.BackupRisk;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/** Chooses the first backup with a sufficiently good catch chance, otherwise the best available one. */
public record BackupRecommendation(Optional<BackupRisk> selected, boolean uncertain) {
    public static final double MINIMUM_CONFIDENT_CATCH_PROBABILITY = 0.80;

    public BackupRecommendation {
        selected = selected == null ? Optional.empty() : selected;
        if (selected.isEmpty() && uncertain) {
            throw new IllegalArgumentException("An empty backup recommendation cannot be marked uncertain");
        }
    }

    public static BackupRecommendation choose(List<BackupRisk> backups) {
        Optional<BackupRisk> firstLikely = backups.stream()
                .filter(backup -> backup.catchProbability() >= MINIMUM_CONFIDENT_CATCH_PROBABILITY)
                .findFirst();
        if (firstLikely.isPresent()) {
            return new BackupRecommendation(firstLikely, false);
        }
        Optional<BackupRisk> best = backups.stream()
                .max(Comparator.comparingDouble(BackupRisk::catchProbability));
        return new BackupRecommendation(best, best.isPresent());
    }
}
