package org.plugin.lastfrontier.world;

/** Durable cursor for the currently generated match world. */
record WorldRotationState(int generation, int nextRegionIndex) {

  WorldRotationState {
    if (generation < 0 || nextRegionIndex < 0) {
      throw new IllegalArgumentException("world rotation state values must not be negative");
    }
  }

  static WorldRotationState initial() {
    return new WorldRotationState(0, 0);
  }
}
