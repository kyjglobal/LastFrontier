package org.plugin.lastfrontier.combat;

import org.bukkit.configuration.ConfigurationSection;

/** Configurable combat balance and kill reward values. */
public record CombatSettings(
    double nonPlayerDamageMultiplier,
    double maximumHealthMultiplier,
    int gunpowderMinimum,
    int gunpowderMaximum,
    double amethystShardChance) {

  public static final double DEFAULT_NON_PLAYER_DAMAGE_MULTIPLIER = 0.5;
  public static final double DEFAULT_MAXIMUM_HEALTH_MULTIPLIER = 2.0;
  public static final int DEFAULT_GUNPOWDER_MINIMUM = 1;
  public static final int DEFAULT_GUNPOWDER_MAXIMUM = 3;
  public static final double DEFAULT_AMETHYST_SHARD_CHANCE = 0.35;

  public CombatSettings {
    if (!Double.isFinite(nonPlayerDamageMultiplier)
        || nonPlayerDamageMultiplier < 0.0
        || nonPlayerDamageMultiplier > 1.0) {
      throw new IllegalArgumentException(
          "combat.non-player-damage-multiplier must be between 0 and 1");
    }
    if (!Double.isFinite(maximumHealthMultiplier)
        || maximumHealthMultiplier <= 0.0
        || maximumHealthMultiplier > 10.0) {
      throw new IllegalArgumentException(
          "combat.maximum-health-multiplier must be greater than 0 and at most 10");
    }
    if (gunpowderMinimum < 1
        || gunpowderMaximum < gunpowderMinimum
        || gunpowderMaximum > 64) {
      throw new IllegalArgumentException(
          "combat.kill-rewards.gunpowder must satisfy 1 <= minimum <= maximum <= 64");
    }
    if (!Double.isFinite(amethystShardChance)
        || amethystShardChance < 0.0
        || amethystShardChance > 1.0) {
      throw new IllegalArgumentException(
          "combat.kill-rewards.amethyst-shard-chance must be between 0 and 1");
    }
  }

  public static CombatSettings from(ConfigurationSection configuration) {
    return new CombatSettings(
        configuration.getDouble(
            "combat.non-player-damage-multiplier", DEFAULT_NON_PLAYER_DAMAGE_MULTIPLIER),
        configuration.getDouble(
            "combat.maximum-health-multiplier", DEFAULT_MAXIMUM_HEALTH_MULTIPLIER),
        configuration.getInt(
            "combat.kill-rewards.gunpowder.minimum", DEFAULT_GUNPOWDER_MINIMUM),
        configuration.getInt(
            "combat.kill-rewards.gunpowder.maximum", DEFAULT_GUNPOWDER_MAXIMUM),
        configuration.getDouble(
            "combat.kill-rewards.amethyst-shard-chance", DEFAULT_AMETHYST_SHARD_CHANCE));
  }
}
