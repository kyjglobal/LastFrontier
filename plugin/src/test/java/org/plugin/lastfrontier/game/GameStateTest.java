package org.plugin.lastfrontier.game;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class GameStateTest {

  @Test
  void normalLifecycleTransitionsAreAllowed() {
    assertTrue(GameState.IDLE.canTransitionTo(GameState.PREPARING));
    assertTrue(GameState.PREPARING.canTransitionTo(GameState.RUNNING));
    assertTrue(GameState.RUNNING.canTransitionTo(GameState.ENDING));
    assertTrue(GameState.ENDING.canTransitionTo(GameState.RESETTING));
    assertTrue(GameState.RESETTING.canTransitionTo(GameState.IDLE));
  }

  @Test
  void recoveryCanMovePreparingOrRunningToResetting() {
    assertTrue(GameState.PREPARING.canTransitionTo(GameState.RESETTING));
    assertTrue(GameState.RUNNING.canTransitionTo(GameState.RESETTING));
  }

  @Test
  void unsafeTransitionsAreRejected() {
    assertFalse(GameState.IDLE.canTransitionTo(GameState.RUNNING));
    assertFalse(GameState.RUNNING.canTransitionTo(GameState.PREPARING));
    assertFalse(GameState.RESETTING.canTransitionTo(GameState.RUNNING));
  }
}
