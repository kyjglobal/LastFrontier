package org.plugin.lastfrontier.border;

/** Pure state snapshot emitted after a border clock operation. */
public record BorderUpdate(
    int stageNumber,
    int stageCount,
    BorderPhase phase,
    BorderPoint center,
    double currentSize,
    int remainingTicks,
    boolean transitionStarted,
    double transitionTargetSize,
    int transitionSeconds,
    boolean stageChanged) {

  public boolean isComplete() {
    return phase == BorderPhase.COMPLETE;
  }
}
