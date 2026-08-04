package org.plugin.lastfrontier.game;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.Test;

class GameManagerTest {

  @Test
  void onlyOneGameCanRunAtATime() {
    GameManager manager = new GameManager(new GameTaskRegistry(), GameLifecycle.NOOP);

    assertTrue(manager.startGame());
    assertEquals(GameState.RUNNING, manager.getState());
    assertFalse(manager.startGame());
    assertEquals(GameState.RUNNING, manager.getState());

    assertTrue(manager.stopGame());
    assertEquals(GameState.IDLE, manager.getState());
    assertFalse(manager.stopGame());
  }

  @Test
  void gameCanStartAndStopAtLeastThreeTimes() {
    GameManager manager = new GameManager(new GameTaskRegistry(), GameLifecycle.NOOP);

    for (int cycle = 0; cycle < 3; cycle++) {
      assertTrue(manager.startGame());
      assertEquals(GameState.RUNNING, manager.getState());
      assertTrue(manager.stopGame());
      assertEquals(GameState.IDLE, manager.getState());
      assertEquals(0, manager.getRegisteredTaskCount());
    }
  }

  @Test
  void failedStartLeavesTheManagerIdleAndClearsTasks() {
    GameTaskRegistry registry = new GameTaskRegistry();
    AtomicBoolean cancelled = new AtomicBoolean();
    registry.register(() -> cancelled.set(true));
    GameManager manager =
        new GameManager(
            registry,
            () ->
                new GameSession(
                    new GameLifecycle() {
                      @Override
                      public void onStarted() {
                        throw new IllegalStateException("start failed");
                      }
                    }));

    assertThrows(IllegalStateException.class, manager::startGame);

    assertEquals(GameState.IDLE, manager.getState());
    assertEquals(0, manager.getRegisteredTaskCount());
    assertTrue(cancelled.get());
  }

  @Test
  void shutdownStopsTheGameAndCancelsRegisteredTasks() {
    GameTaskRegistry registry = new GameTaskRegistry();
    AtomicBoolean cancelled = new AtomicBoolean();
    registry.register(() -> cancelled.set(true));
    GameManager manager = new GameManager(registry, GameLifecycle.NOOP);
    manager.startGame();

    manager.shutdown();

    assertEquals(GameState.IDLE, manager.getState());
    assertEquals(0, manager.getRegisteredTaskCount());
    assertTrue(cancelled.get());
  }
}
