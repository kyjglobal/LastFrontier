package org.plugin.lastfrontier.game;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.plugin.lastfrontier.game.GameTaskRegistry.CancellableTask;

class GameTaskRegistryTest {

  @Test
  void cancelAllCancelsEveryRegisteredTaskAndClearsTheRegistry() {
    GameTaskRegistry registry = new GameTaskRegistry();
    AtomicInteger cancellations = new AtomicInteger();
    registry.register(cancellations::incrementAndGet);
    registry.register(cancellations::incrementAndGet);

    assertEquals(2, registry.cancelAll());
    assertEquals(2, cancellations.get());
    assertEquals(0, registry.size());
    assertEquals(0, registry.cancelAll());
  }

  @Test
  void anUnregisteredTaskIsNotCancelled() {
    GameTaskRegistry registry = new GameTaskRegistry();
    AtomicInteger cancellations = new AtomicInteger();
    CancellableTask task = cancellations::incrementAndGet;
    registry.register(task);

    assertTrue(registry.unregister(task));
    assertFalse(registry.unregister(task));
    assertEquals(0, registry.cancelAll());
    assertEquals(0, cancellations.get());
  }

  @Test
  void oneCancellationFailureDoesNotSkipOtherTasksOrLeaveStateBehind() {
    GameTaskRegistry registry = new GameTaskRegistry();
    AtomicInteger successfulCancellations = new AtomicInteger();
    registry.register(() -> { throw new IllegalStateException("cancel failed"); });
    registry.register(successfulCancellations::incrementAndGet);

    assertThrows(IllegalStateException.class, registry::cancelAll);

    assertEquals(1, successfulCancellations.get());
    assertEquals(0, registry.size());
  }
}
