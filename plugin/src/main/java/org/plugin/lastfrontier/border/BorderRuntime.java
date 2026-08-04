package org.plugin.lastfrontier.border;

import java.util.Objects;
import java.util.Optional;

/** Tick-driven pure state machine for waiting and synchronized border transitions. */
public final class BorderRuntime {

  public static final int TICKS_PER_SECOND = 20;

  private final BorderPlan plan;
  private int stageIndex;
  private BorderPhase phase;
  private int remainingTicks;
  private int transitionTotalTicks;
  private int transitionElapsedTicks;

  public BorderRuntime(BorderPlan plan) {
    this.plan = Objects.requireNonNull(plan, "plan");
    phase = plan.targets().size() == 1 ? BorderPhase.COMPLETE : BorderPhase.WAITING;
    remainingTicks = current().stage().waitSeconds() * TICKS_PER_SECOND;
  }

  public BorderUpdate tick() {
    if (phase == BorderPhase.COMPLETE) {
      return snapshot(false, Double.NaN, 0, false);
    }

    if (phase == BorderPhase.WAITING) {
      if (remainingTicks > 0) {
        remainingTicks--;
        if (remainingTicks > 0) {
          return snapshot(false, Double.NaN, 0, false);
        }
      }
      return beginTransition();
    }

    transitionElapsedTicks++;
    if (transitionElapsedTicks >= transitionTotalTicks) {
      return completeTransition(false);
    }
    return snapshot(false, Double.NaN, 0, false);
  }

  public Optional<BorderUpdate> forceAdvance() {
    if (phase == BorderPhase.COMPLETE || stageIndex + 1 >= plan.targets().size()) {
      return Optional.empty();
    }
    return Optional.of(completeTransition(false));
  }

  public BorderUpdate snapshot() {
    return snapshot(false, Double.NaN, 0, false);
  }

  public Optional<BorderStageTarget> nextTarget() {
    if (stageIndex + 1 >= plan.targets().size()) {
      return Optional.empty();
    }
    return Optional.of(plan.targets().get(stageIndex + 1));
  }

  private BorderUpdate beginTransition() {
    BorderStageTarget next = plan.targets().get(stageIndex + 1);
    transitionTotalTicks = current().stage().shrinkSeconds() * TICKS_PER_SECOND;
    transitionElapsedTicks = 0;
    phase = BorderPhase.SHRINKING;
    if (transitionTotalTicks == 0) {
      BorderUpdate completed = completeTransition(true);
      return new BorderUpdate(
          completed.stageNumber(),
          completed.stageCount(),
          completed.phase(),
          completed.center(),
          completed.currentSize(),
          completed.remainingTicks(),
          true,
          next.stage().size(),
          0,
          true);
    }
    return snapshot(
        true, next.stage().size(), current().stage().shrinkSeconds(), false);
  }

  private BorderUpdate completeTransition(boolean transitionStarted) {
    stageIndex++;
    transitionElapsedTicks = 0;
    transitionTotalTicks = 0;
    if (stageIndex + 1 >= plan.targets().size()) {
      phase = BorderPhase.COMPLETE;
      remainingTicks = 0;
    } else {
      phase = BorderPhase.WAITING;
      remainingTicks = current().stage().waitSeconds() * TICKS_PER_SECOND;
    }
    return snapshot(transitionStarted, current().stage().size(), 0, true);
  }

  private BorderUpdate snapshot(
      boolean transitionStarted,
      double transitionTargetSize,
      int transitionSeconds,
      boolean stageChanged) {
    BorderPoint center = current().center();
    double size = current().stage().size();
    int visibleRemainingTicks = remainingTicks;
    if (phase == BorderPhase.SHRINKING) {
      BorderStageTarget next = plan.targets().get(stageIndex + 1);
      double progress = (double) transitionElapsedTicks / transitionTotalTicks;
      center = current().center().interpolate(next.center(), progress);
      size = current().stage().size() + (next.stage().size() - current().stage().size()) * progress;
      visibleRemainingTicks = Math.max(0, transitionTotalTicks - transitionElapsedTicks);
    }
    return new BorderUpdate(
        stageIndex + 1,
        plan.targets().size(),
        phase,
        center,
        size,
        visibleRemainingTicks,
        transitionStarted,
        transitionTargetSize,
        transitionSeconds,
        stageChanged);
  }

  private BorderStageTarget current() {
    return plan.targets().get(stageIndex);
  }
}
