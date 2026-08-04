package org.plugin.lastfrontier.downed;

import org.bukkit.configuration.ConfigurationSection;

/** Validated timings and ranges for the downed and revive system. */
public record DownedSettings(
    int bleedoutSeconds,
    int bleedoutStackPenaltySeconds,
    int minimumBleedoutSeconds,
    int reviveDurationSeconds,
    double reviveRangeBlocks,
    double reviveHealthRatio,
    double movementSpeedMultiplier,
    int updateTicks) {

  public static final int DEFAULT_BLEEDOUT_SECONDS = 60;
  public static final int DEFAULT_BLEEDOUT_STACK_PENALTY_SECONDS = 10;
  public static final int DEFAULT_MINIMUM_BLEEDOUT_SECONDS = 10;
  public static final int DEFAULT_REVIVE_DURATION_SECONDS = 5;
  public static final double DEFAULT_REVIVE_RANGE_BLOCKS = 2.0;
  public static final double DEFAULT_REVIVE_HEALTH_RATIO = 0.30;
  public static final double DEFAULT_MOVEMENT_SPEED_MULTIPLIER = 0.20;
  public static final int DEFAULT_UPDATE_TICKS = 2;

  public DownedSettings {
    if (bleedoutSeconds < 1 || bleedoutSeconds > 3_600) {
      throw new IllegalArgumentException("downed.bleedout-seconds must be between 1 and 3600");
    }
    if (bleedoutStackPenaltySeconds < 0 || bleedoutStackPenaltySeconds > 3_600) {
      throw new IllegalArgumentException(
          "downed.bleedout-stack-penalty-seconds must be between 0 and 3600");
    }
    if (minimumBleedoutSeconds < 1 || minimumBleedoutSeconds > bleedoutSeconds) {
      throw new IllegalArgumentException(
          "downed.minimum-bleedout-seconds must be between 1 and downed.bleedout-seconds");
    }
    if (reviveDurationSeconds < 1 || reviveDurationSeconds > 300) {
      throw new IllegalArgumentException(
          "downed.revive-duration-seconds must be between 1 and 300");
    }
    if (!Double.isFinite(reviveRangeBlocks)
        || reviveRangeBlocks < 0.5
        || reviveRangeBlocks > 10.0) {
      throw new IllegalArgumentException(
          "downed.revive-range-blocks must be between 0.5 and 10");
    }
    if (!Double.isFinite(reviveHealthRatio)
        || reviveHealthRatio <= 0.0
        || reviveHealthRatio > 1.0) {
      throw new IllegalArgumentException(
          "downed.revive-health-ratio must be greater than 0 and at most 1");
    }
    if (!Double.isFinite(movementSpeedMultiplier)
        || movementSpeedMultiplier <= 0.0
        || movementSpeedMultiplier > 1.0) {
      throw new IllegalArgumentException(
          "downed.movement-speed-multiplier must be greater than 0 and at most 1");
    }
    if (updateTicks < 1 || updateTicks > 20) {
      throw new IllegalArgumentException("downed.update-ticks must be between 1 and 20");
    }
  }

  public static DownedSettings from(ConfigurationSection configuration) {
    return new DownedSettings(
        configuration.getInt("downed.bleedout-seconds", DEFAULT_BLEEDOUT_SECONDS),
        configuration.getInt(
            "downed.bleedout-stack-penalty-seconds",
            DEFAULT_BLEEDOUT_STACK_PENALTY_SECONDS),
        configuration.getInt(
            "downed.minimum-bleedout-seconds", DEFAULT_MINIMUM_BLEEDOUT_SECONDS),
        configuration.getInt(
            "downed.revive-duration-seconds", DEFAULT_REVIVE_DURATION_SECONDS),
        configuration.getDouble("downed.revive-range-blocks", DEFAULT_REVIVE_RANGE_BLOCKS),
        configuration.getDouble("downed.revive-health-ratio", DEFAULT_REVIVE_HEALTH_RATIO),
        configuration.getDouble(
            "downed.movement-speed-multiplier", DEFAULT_MOVEMENT_SPEED_MULTIPLIER),
        configuration.getInt("downed.update-ticks", DEFAULT_UPDATE_TICKS));
  }

  public int bleedoutTicks() {
    return Math.multiplyExact(bleedoutSeconds, 20);
  }

  public int bleedoutSecondsForStack(int stack) {
    if (stack < 1) {
      throw new IllegalArgumentException("downed stack must be at least 1");
    }
    long reduction = (long) (stack - 1) * bleedoutStackPenaltySeconds;
    return (int) Math.max(minimumBleedoutSeconds, bleedoutSeconds - reduction);
  }

  public int bleedoutTicksForStack(int stack) {
    return Math.multiplyExact(bleedoutSecondsForStack(stack), 20);
  }

  public int reviveDurationTicks() {
    return Math.multiplyExact(reviveDurationSeconds, 20);
  }
}
