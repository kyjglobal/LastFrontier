package org.plugin.lastfrontier.game;

/** Hooks for server-facing work around the pure game session state machine. */
public interface GameLifecycle {

  GameLifecycle NOOP = new GameLifecycle() {};

  default void onPreparing() {}

  default void onStarted() {}

  default void onEnding() {}

  default void onResetting() {}
}
