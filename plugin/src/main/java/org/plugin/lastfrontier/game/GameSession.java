package org.plugin.lastfrontier.game;

import java.util.Objects;

/** Owns one game run and guarantees that failed lifecycle work returns to {@link GameState#IDLE}. */
public final class GameSession {

  private final GameLifecycle lifecycle;
  private GameState state = GameState.IDLE;

  public GameSession() {
    this(GameLifecycle.NOOP);
  }

  public GameSession(GameLifecycle lifecycle) {
    this.lifecycle = Objects.requireNonNull(lifecycle, "lifecycle");
  }

  public synchronized GameState getState() {
    return state;
  }

  public synchronized void start() {
    if (state != GameState.IDLE) {
      throw new IllegalStateException("A game session can only start from IDLE, but was " + state + '.');
    }

    transitionTo(GameState.PREPARING);
    try {
      lifecycle.onPreparing();
      transitionTo(GameState.RUNNING);
      lifecycle.onStarted();
    } catch (RuntimeException exception) {
      RuntimeException cleanupFailure = resetToIdle();
      if (cleanupFailure != null) {
        exception.addSuppressed(cleanupFailure);
      }
      throw exception;
    }
  }

  public synchronized boolean stop() {
    if (state == GameState.IDLE) {
      return false;
    }

    RuntimeException failure = resetToIdle();
    if (failure != null) {
      throw failure;
    }
    return true;
  }

  private RuntimeException resetToIdle() {
    RuntimeException failure = null;

    if (state == GameState.PREPARING || state == GameState.RUNNING) {
      transitionTo(GameState.ENDING);
      failure = runCleanupStep(lifecycle::onEnding, failure);
    }

    if (state == GameState.ENDING) {
      transitionTo(GameState.RESETTING);
    }

    if (state == GameState.RESETTING) {
      failure = runCleanupStep(lifecycle::onResetting, failure);
      transitionTo(GameState.IDLE);
    }

    return failure;
  }

  private RuntimeException runCleanupStep(Runnable cleanupStep, RuntimeException previousFailure) {
    try {
      cleanupStep.run();
      return previousFailure;
    } catch (RuntimeException exception) {
      if (previousFailure == null) {
        return exception;
      }
      previousFailure.addSuppressed(exception);
      return previousFailure;
    }
  }

  private void transitionTo(GameState next) {
    if (!state.canTransitionTo(next)) {
      throw new IllegalStateException("Invalid game state transition: " + state + " -> " + next);
    }
    state = next;
  }
}
