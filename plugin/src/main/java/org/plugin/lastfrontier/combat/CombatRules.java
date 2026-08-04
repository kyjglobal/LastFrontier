package org.plugin.lastfrontier.combat;

import java.util.Objects;
import java.util.Random;

/** Pure damage and reward calculations. */
public final class CombatRules {

  private final CombatSettings settings;

  public CombatRules(CombatSettings settings) {
    this.settings = Objects.requireNonNull(settings, "settings");
  }

  public double adjustedDamage(double originalDamage, boolean hasPlayerAttacker) {
    if (!Double.isFinite(originalDamage) || originalDamage < 0.0) {
      throw new IllegalArgumentException("originalDamage must be finite and non-negative");
    }
    return hasPlayerAttacker
        ? originalDamage
        : originalDamage * settings.nonPlayerDamageMultiplier();
  }

  public CombatReward rollReward(Random random) {
    Objects.requireNonNull(random, "random");
    int gunpowder =
        settings.gunpowderMinimum()
            + random.nextInt(settings.gunpowderMaximum() - settings.gunpowderMinimum() + 1);
    int amethystShards = random.nextDouble() < settings.amethystShardChance() ? 1 : 0;
    return new CombatReward(gunpowder, amethystShards);
  }
}
