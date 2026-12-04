package org.plugin.lastfrontier.border;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class BorderRuntimeTest {

  @Test
  void waitAndShrinkUseTheConfiguredNumberOfTicks() {
    BorderRuntime runtime =
        runtime(
            new BorderStage(100, 1, 1, 1),
            new BorderStage(50, 2, 0, 2),
            new BorderStage(10, 0, 0, 3));

    for (int tick = 1; tick < 20; tick++) {
      BorderUpdate update = runtime.tick();
      assertEquals(BorderPhase.WAITING, update.phase());
      assertFalse(update.transitionStarted());
    }
    BorderUpdate transition = runtime.tick();
    assertTrue(transition.transitionStarted());
    assertEquals(BorderPhase.SHRINKING, transition.phase());
    assertEquals(50.0, transition.transitionTargetSize());
    assertEquals(1, transition.transitionSeconds());
    assertEquals(20, transition.remainingTicks());

    for (int tick = 1; tick < 10; tick++) {
      assertEquals(BorderPhase.SHRINKING, runtime.tick().phase());
    }
    BorderUpdate halfway = runtime.tick();
    assertEquals(BorderPhase.SHRINKING, halfway.phase());
    assertEquals(75.0, halfway.currentSize());
    assertEquals(new BorderPoint(12.5, -6.25), halfway.center());
    assertEquals(10, halfway.remainingTicks());
    for (int tick = 11; tick < 20; tick++) {
      assertEquals(BorderPhase.SHRINKING, runtime.tick().phase());
    }
    BorderUpdate arrived = runtime.tick();
    assertTrue(arrived.stageChanged());
    assertEquals(2, arrived.stageNumber());
    assertEquals(BorderPhase.WAITING, arrived.phase());
    assertEquals(40, arrived.remainingTicks());
  }

  @Test
  void zeroSecondTransitionAdvancesWithoutDivision() {
    BorderRuntime runtime =
        runtime(new BorderStage(100, 0, 0, 1), new BorderStage(10, 0, 0, 2));

    BorderUpdate update = runtime.tick();

    assertTrue(update.transitionStarted());
    assertTrue(update.stageChanged());
    assertTrue(update.isComplete());
    assertEquals(10.0, update.currentSize());
    assertEquals(new BorderPoint(25, -12.5), update.center());
  }

  @Test
  void forcedAdvanceMovesExactlyOneStageAndStopsAtTheEnd() {
    BorderRuntime runtime =
        runtime(
            new BorderStage(100, 100, 10, 1),
            new BorderStage(50, 100, 10, 2),
            new BorderStage(10, 0, 0, 3));

    BorderUpdate second = runtime.forceAdvance().orElseThrow();
    assertEquals(2, second.stageNumber());
    assertEquals(BorderPhase.WAITING, second.phase());

    BorderUpdate last = runtime.forceAdvance().orElseThrow();
    assertEquals(3, last.stageNumber());
    assertTrue(last.isComplete());
    assertTrue(runtime.forceAdvance().isEmpty());

    BorderUpdate unchanged = runtime.tick();
    assertEquals(3, unchanged.stageNumber());
    assertTrue(unchanged.isComplete());
  }

  @Test
  void singleStagePlanIsImmediatelyComplete() {
    BorderRuntime runtime = runtime(new BorderStage(10, 500, 100, 1));

    assertTrue(runtime.snapshot().isComplete());
    assertTrue(runtime.tick().isComplete());
    assertTrue(runtime.forceAdvance().isEmpty());
  }

  private BorderRuntime runtime(BorderStage... stages) {
    List<BorderStageTarget> targets = new java.util.ArrayList<>();
    for (int index = 0; index < stages.length; index++) {
      targets.add(new BorderStageTarget(stages[index], new BorderPoint(index * 25.0, index * -12.5)));
    }
    return new BorderRuntime(new BorderPlan(targets));
  }
}
