package org.plugin.lastfrontier.game;

/** Represents the lifecycle of the single active battle royale session. */
public enum GameState {
  IDLE,
  PREPARING,
  RUNNING,
  ENDING,
  RESETTING;

  public boolean isActive() {
    return this != IDLE;
  }

  public boolean canTransitionTo(GameState next) {
    return switch (this) {
      case IDLE -> next == PREPARING;
      case PREPARING -> next == RUNNING || next == ENDING || next == RESETTING;
      case RUNNING -> next == ENDING || next == RESETTING;
      case ENDING -> next == RESETTING;
      case RESETTING -> next == IDLE;
    };
  }
}
