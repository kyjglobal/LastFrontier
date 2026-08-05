package org.plugin.lastfrontier.border;

import org.bukkit.configuration.file.YamlConfiguration;

/** Validated visual settings for the passable particle border. */
public record BorderParticleSettings(
    boolean enabled,
    int intervalTicks,
    double renderDistance,
    double segmentLength,
    int particlesPerSegment,
    double wallHeight,
    double verticalCenterOffset,
    float particleSize) {

  public static final BorderParticleSettings DEFAULTS =
      new BorderParticleSettings(true, 10, 48.0, 8.0, 20, 32.0, 4.0, 1.4F);

  public BorderParticleSettings {
    if (intervalTicks < 1 || intervalTicks > 200) {
      throw new IllegalArgumentException("particle-wall interval-ticks must be between 1 and 200");
    }
    validateFiniteRange(renderDistance, 4.0, 128.0, "render-distance");
    validateFiniteRange(segmentLength, 1.0, 32.0, "segment-length");
    if (particlesPerSegment < 1 || particlesPerSegment > 100) {
      throw new IllegalArgumentException(
          "particle-wall particles-per-segment must be between 1 and 100");
    }
    validateFiniteRange(wallHeight, 4.0, 128.0, "wall-height");
    validateFiniteRange(verticalCenterOffset, -64.0, 64.0, "vertical-center-offset");
    validateFiniteRange(particleSize, 0.1, 4.0, "particle-size");
  }

  static BorderParticleSettings from(YamlConfiguration configuration) {
    String root = "particle-wall.";
    BorderParticleSettings defaults = DEFAULTS;
    return new BorderParticleSettings(
        configuration.getBoolean(root + "enabled", defaults.enabled()),
        configuration.getInt(root + "interval-ticks", defaults.intervalTicks()),
        configuration.getDouble(root + "render-distance", defaults.renderDistance()),
        configuration.getDouble(root + "segment-length", defaults.segmentLength()),
        configuration.getInt(root + "particles-per-segment", defaults.particlesPerSegment()),
        configuration.getDouble(root + "wall-height", defaults.wallHeight()),
        configuration.getDouble(
            root + "vertical-center-offset", defaults.verticalCenterOffset()),
        (float) configuration.getDouble(root + "particle-size", defaults.particleSize()));
  }

  private static void validateFiniteRange(double value, double minimum, double maximum, String name) {
    if (!Double.isFinite(value) || value < minimum || value > maximum) {
      throw new IllegalArgumentException(
          "particle-wall " + name + " must be between " + minimum + " and " + maximum);
    }
  }
}
