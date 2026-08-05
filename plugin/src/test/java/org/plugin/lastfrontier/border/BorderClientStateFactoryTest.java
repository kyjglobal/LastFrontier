package org.plugin.lastfrontier.border;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.junit.jupiter.api.Test;

class BorderClientStateFactoryTest {

  private final BorderClientStateFactory factory = new BorderClientStateFactory();

  @Test
  void waitingStateInitializesAStaticClientBorder() {
    BorderRuntime runtime = runtime(2, 3);

    BorderClientState state = factory.create(runtime, settings());

    assertEquals(100.0, state.centerX());
    assertEquals(200.0, state.centerZ());
    assertEquals(2500.0, state.currentSize());
    assertEquals(2500.0, state.targetSize());
    assertEquals(0L, state.transitionMillis());
    assertEquals(7, state.warningDistance());
    assertEquals(15, state.warningTimeSeconds());
  }

  @Test
  void shrinkingStateIncludesTargetSizeAndRemainingMilliseconds() {
    BorderRuntime runtime = runtime(0, 3);
    runtime.tick();

    BorderClientState state = factory.create(runtime, settings());

    assertEquals(2500.0, state.currentSize());
    assertEquals(1800.0, state.targetSize());
    assertEquals(3000L, state.transitionMillis());
  }

  private BorderRuntime runtime(int waitSeconds, int shrinkSeconds) {
    return new BorderRuntime(
        new BorderPlan(
            List.of(
                new BorderStageTarget(
                    new BorderStage(2500, waitSeconds, shrinkSeconds, 1.0),
                    new BorderPoint(100, 200)),
                new BorderStageTarget(
                    new BorderStage(1800, 1, 1, 2.0),
                    new BorderPoint(150, 250)))));
  }

  private BorderSettings settings() {
    return new BorderSettings(
        -1000,
        1000,
        -1000,
        1000,
        7,
        15,
        20,
        0.25,
        List.of(
            new BorderStage(2500, 1, 3, 1.0),
            new BorderStage(1800, 1, 1, 2.0)));
  }
}
