package org.plugin.lastfrontier.border;

import java.util.Optional;

/** Read-only structured border state intended for status displays. */
public record BorderUiState(
    int stageNumber,
    int stageCount,
    BorderPhase phase,
    long remainingSeconds,
    double remainingProgress,
    BorderZone currentZone,
    Optional<BorderZone> nextZone) {

  public BorderUiState {
    if (stageNumber < 1 || stageCount < stageNumber) {
      throw new IllegalArgumentException("border stage numbers must be ordered and positive");
    }
    if (phase == null || currentZone == null || nextZone == null) {
      throw new IllegalArgumentException("border UI state values must not be null");
    }
    remainingSeconds = Math.max(0L, remainingSeconds);
    remainingProgress = Math.max(0.0, Math.min(1.0, remainingProgress));
  }
}
