package org.plugin.lastfrontier.team;

import org.bukkit.configuration.file.FileConfiguration;

/** Validated settings for team allocation and initial spawn placement. */
public record TeamSettings(
    int teamCount,
    int startingExperienceLevels,
    boolean friendlyFire,
    double centerX,
    double centerZ,
    double spawnRadius,
    double angleOffsetDegrees,
    int safeSearchRadius,
    int verticalClearance) {

  public static final boolean DEFAULT_FRIENDLY_FIRE = true;

  public TeamSettings {
    if (teamCount < 1 || teamCount > 16) {
      throw new IllegalArgumentException("teams.count must be between 1 and 16");
    }
    if (startingExperienceLevels < 0 || startingExperienceLevels > 10_000) {
      throw new IllegalArgumentException(
          "teams.starting-experience-levels must be between 0 and 10000");
    }
    if (!Double.isFinite(centerX) || !Double.isFinite(centerZ)) {
      throw new IllegalArgumentException("team spawn center must be finite");
    }
    if (!Double.isFinite(spawnRadius) || spawnRadius <= 0.0) {
      throw new IllegalArgumentException("teams.spawn.radius must be a finite positive number");
    }
    if (!Double.isFinite(angleOffsetDegrees)) {
      throw new IllegalArgumentException("teams.spawn.angle-offset-degrees must be finite");
    }
    if (safeSearchRadius < 0 || safeSearchRadius > 256) {
      throw new IllegalArgumentException(
          "teams.spawn.safe-search-radius must be between 0 and 256");
    }
    if (verticalClearance < 2 || verticalClearance > 4) {
      throw new IllegalArgumentException(
          "teams.spawn.vertical-clearance must be between 2 and 4");
    }
  }

  public static TeamSettings from(FileConfiguration configuration) {
    return new TeamSettings(
        configuration.getInt("teams.count", 2),
        configuration.getInt("teams.starting-experience-levels", 180),
        configuration.getBoolean("teams.friendly-fire", DEFAULT_FRIENDLY_FIRE),
        configuration.getDouble("teams.spawn.center-x", 0.0),
        configuration.getDouble("teams.spawn.center-z", 0.0),
        configuration.getDouble("teams.spawn.radius", Math.sqrt(2.0 * 750.0 * 750.0)),
        configuration.getDouble("teams.spawn.angle-offset-degrees", 45.0),
        configuration.getInt("teams.spawn.safe-search-radius", 64),
        configuration.getInt("teams.spawn.vertical-clearance", 2));
  }
}
