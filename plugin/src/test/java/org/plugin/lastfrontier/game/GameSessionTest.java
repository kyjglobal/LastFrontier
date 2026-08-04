package org.plugin.lastfrontier.game;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class GameSessionTest {

  @Test
  void startAndStopFollowTheCompleteLifecycle() {
    List<String> events = new ArrayList<>();
    GameSession session = new GameSession(recordingLifecycle(events));

    session.start();

    assertEquals(GameState.RUNNING, session.getState());
    assertEquals(List.of("preparing", "started"), events);

    assertTrue(session.stop());
    assertEquals(GameState.IDLE, session.getState());
    assertEquals(List.of("preparing", "started", "ending", "resetting"), events);
  }

  @Test
  void duplicateStartIsRejectedWithoutDamagingTheRunningSession() {
    GameSession session = new GameSession();
    session.start();

    assertThrows(IllegalStateException.class, session::start);
    assertEquals(GameState.RUNNING, session.getState());
  }

  @Test
  void stoppingAnIdleSessionIsSafe() {
    GameSession session = new GameSession();

    assertFalse(session.stop());
    assertEquals(GameState.IDLE, session.getState());
  }

  @Test
  void startFailureRunsCleanupAndReturnsToIdle() {
    List<String> events = new ArrayList<>();
    GameLifecycle lifecycle =
        new GameLifecycle() {
          @Override
          public void onPreparing() {
            events.add("preparing");
          }

          @Override
          public void onStarted() {
            events.add("started");
            throw new IllegalStateException("start failed");
          }

          @Override
          public void onEnding() {
            events.add("ending");
          }

          @Override
          public void onResetting() {
            events.add("resetting");
          }
        };
    GameSession session = new GameSession(lifecycle);

    assertThrows(IllegalStateException.class, session::start);

    assertEquals(GameState.IDLE, session.getState());
    assertEquals(List.of("preparing", "started", "ending", "resetting"), events);
  }

  @Test
  void cleanupFailuresDoNotPreventIdleRecovery() {
    GameLifecycle lifecycle =
        new GameLifecycle() {
          @Override
          public void onEnding() {
            throw new IllegalStateException("ending failed");
          }

          @Override
          public void onResetting() {
            throw new IllegalArgumentException("resetting failed");
          }
        };
    GameSession session = new GameSession(lifecycle);
    session.start();

    RuntimeException exception = assertThrows(RuntimeException.class, session::stop);

    assertEquals("ending failed", exception.getMessage());
    assertEquals(1, exception.getSuppressed().length);
    assertEquals(GameState.IDLE, session.getState());
  }

  private static GameLifecycle recordingLifecycle(List<String> events) {
    return new GameLifecycle() {
      @Override
      public void onPreparing() {
        events.add("preparing");
      }

      @Override
      public void onStarted() {
        events.add("started");
      }

      @Override
      public void onEnding() {
        events.add("ending");
      }

      @Override
      public void onResetting() {
        events.add("resetting");
      }
    };
  }
}
