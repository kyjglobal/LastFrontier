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
    float particleSize,
    int accentParticlesPerSegment,
    float accentParticleSize) {

  public static final BorderParticleSettings DEFAULTS =
      new BorderParticleSettings(true, 5, 64.0, 6.0, 36, 24.0, 2.0, 2.2F, 8, 1.2F);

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
    if (accentParticlesPerSegment < 0 || accentParticlesPerSegment > 100) {
      throw new IllegalArgumentException(
          "particle-wall accent-particles-per-segment must be between 0 and 100");
    }
    validateFiniteRange(accentParticleSize, 0.1, 4.0, "accent-particle-size");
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
        (float) configuration.getDouble(root + "particle-size", defaults.particleSize()),
        configuration.getInt(
            root + "accent-particles-per-segment", defaults.accentParticlesPerSegment()),
        (float)
            configuration.getDouble(
                root + "accent-particle-size", defaults.accentParticleSize()));
  }

  private static void validateFiniteRange(double value, double minimum, double maximum, String name) {
    if (!Double.isFinite(value) || value < minimum || value > maximum) {
      throw new IllegalArgumentException(
          "particle-wall " + name + " must be between " + minimum + " and " + maximum);
    }
  }
}
