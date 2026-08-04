package org.plugin.lastfrontier.combat;

/** One rolled kill reward. */
public record CombatReward(int gunpowder, int amethystShards) {

  public CombatReward {
    if (gunpowder < 0 || amethystShards < 0) {
      throw new IllegalArgumentException("reward amounts must not be negative");
    }
  }
}
