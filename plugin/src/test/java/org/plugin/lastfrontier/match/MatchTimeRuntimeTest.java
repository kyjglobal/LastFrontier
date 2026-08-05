package org.plugin.lastfrontier.match;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class MatchTimeRuntimeTest {

  @Test
  void startsSuddenDeathAndEscalatesDamageAtConfiguredSeconds() {
    MatchTimeRuntime runtime = new MatchTimeRuntime(settings());

    MatchTimeUpdate update = null;
    for (int second = 1; second <= 60; second++) {
      update = runtime.advance();
    }
    assertTrue(update.suddenDeath());
    assertTrue(update.suddenDeathStarted());
    assertEquals(2.5, update.damagePercent());

    for (int second = 0; second < 30; second++) {
      update = runtime.advance();
    }
    assertEquals(5.0, update.damagePercent());
    assertEquals(30, update.remainingSeconds());
  }

  @Test
  void reachesHardLimitExactlyAtMaximumDuration() {
    MatchTimeRuntime runtime = new MatchTimeRuntime(settings());
    MatchTimeUpdate update = null;
    for (int second = 1; second <= 120; second++) {
      update = runtime.advance();
    }

    assertTrue(update.hardLimitReached());
    assertEquals(0, update.remainingSeconds());
    assertFalse(runtime.snapshot().suddenDeathStarted());
  }

  private MatchTimeSettings settings() {
    return new MatchTimeSettings(
        120,
        true,
        60,
        20,
        List.of(
            new SuddenDeathStage(0, 2.5),
            new SuddenDeathStage(30, 5.0),
            new SuddenDeathStage(60, 10.0)));
  }
}
