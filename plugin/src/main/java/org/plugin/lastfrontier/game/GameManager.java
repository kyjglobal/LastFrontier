package org.plugin.lastfrontier.game;

import java.util.Objects;
import java.util.function.Supplier;

/** Coordinates the single active game session and its registered tasks. */
public final class GameManager {

  private final GameTaskRegistry taskRegistry;
  private final Supplier<GameSession> sessionFactory;
  private GameSession currentSession;

  public GameManager(GameTaskRegistry taskRegistry, GameLifecycle lifecycle) {
    this(taskRegistry, () -> new GameSession(lifecycle));
  }

  public GameManager(GameTaskRegistry taskRegistry, Supplier<GameSession> sessionFactory) {
    this.taskRegistry = Objects.requireNonNull(taskRegistry, "taskRegistry");
    this.sessionFactory = Objects.requireNonNull(sessionFactory, "sessionFactory");
  }

  public synchronized GameState getState() {
    return currentSession == null ? GameState.IDLE : currentSession.getState();
  }

  public int getRegisteredTaskCount() {
    return taskRegistry.size();
  }

  public synchronized boolean startGame() {
    if (currentSession != null && currentSession.getState().isActive()) {
      return false;
    }

    try {
      GameSession newSession = Objects.requireNonNull(sessionFactory.get(), "sessionFactory result");
      currentSession = newSession;
      newSession.start();
      return true;
    } catch (RuntimeException exception) {
      currentSession = null;
      addCleanupFailure(exception);
      throw exception;
    }
  }

  public synchronized boolean stopGame() {
    if (currentSession == null || !currentSession.getState().isActive()) {
      currentSession = null;
      taskRegistry.cancelAll();
      return false;
    }

    RuntimeException failure = null;
    try {
      currentSession.stop();
    } catch (RuntimeException exception) {
      failure = exception;
    } finally {
      currentSession = null;
      try {
        taskRegistry.cancelAll();
      } catch (RuntimeException cleanupException) {
        if (failure == null) {
          failure = cleanupException;
        } else {
          failure.addSuppressed(cleanupException);
        }
      }
    }

    if (failure != null) {
      throw failure;
    }
    return true;
  }

  public synchronized void shutdown() {
    if (currentSession != null && currentSession.getState().isActive()) {
      stopGame();
      return;
    }

    currentSession = null;
    taskRegistry.cancelAll();
  }

  private void addCleanupFailure(RuntimeException exception) {
    try {
      taskRegistry.cancelAll();
    } catch (RuntimeException cleanupException) {
      exception.addSuppressed(cleanupException);
    }
  }
}
