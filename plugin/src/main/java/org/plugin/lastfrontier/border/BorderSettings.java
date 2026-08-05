package org.plugin.lastfrontier.border;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.bukkit.configuration.file.YamlConfiguration;

/** Validated border bounds, damage rules and ordered stage definitions. */
public record BorderSettings(
    double minCenterX,
    double maxCenterX,
    double minCenterZ,
    double maxCenterZ,
    int warningDistance,
    int warningTimeSeconds,
    int damageIntervalTicks,
    double distanceDamagePercentPerQuarter,
    BorderParticleSettings particleWall,
    List<BorderStage> stages) {

  public BorderSettings {
    validateRange(minCenterX, maxCenterX, "initial-center X");
    validateRange(minCenterZ, maxCenterZ, "initial-center Z");
    if (warningDistance < 0 || warningDistance > 10_000) {
      throw new IllegalArgumentException("border warning-distance must be between 0 and 10000");
    }
    if (warningTimeSeconds < 0 || warningTimeSeconds > 86_400) {
      throw new IllegalArgumentException(
          "border warning-time-seconds must be between 0 and 86400");
    }
    if (damageIntervalTicks < 1 || damageIntervalTicks > 200) {
      throw new IllegalArgumentException("border damage-interval-ticks must be between 1 and 200");
    }
    if (!Double.isFinite(distanceDamagePercentPerQuarter)
        || distanceDamagePercentPerQuarter < 0.0
        || distanceDamagePercentPerQuarter > 100.0) {
      throw new IllegalArgumentException(
          "border distance-damage-percent-per-quarter must be between 0 and 100");
    }
    if (particleWall == null) {
      throw new IllegalArgumentException("border particle-wall settings must not be null");
    }
    stages = List.copyOf(stages);
    if (stages.isEmpty()) {
      throw new IllegalArgumentException("border stages must not be empty");
    }
    double initialHalfSize = stages.get(0).size() / 2.0;
    if (maximumAbsolute(minCenterX, maxCenterX) + initialHalfSize > 29_999_984.0
        || maximumAbsolute(minCenterZ, maxCenterZ) + initialHalfSize > 29_999_984.0) {
      throw new IllegalArgumentException("initial border must stay within the Minecraft world limit");
    }
    for (int index = 1; index < stages.size(); index++) {
      if (stages.get(index).size() >= stages.get(index - 1).size()) {
        throw new IllegalArgumentException("border stage sizes must be strictly decreasing");
      }
    }
  }

  /** Compatibility constructor for pure tests and callers that use the visual defaults. */
  public BorderSettings(
      double minCenterX,
      double maxCenterX,
      double minCenterZ,
      double maxCenterZ,
      int warningDistance,
      int warningTimeSeconds,
      int damageIntervalTicks,
      double distanceDamagePercentPerQuarter,
      List<BorderStage> stages) {
    this(
        minCenterX,
        maxCenterX,
        minCenterZ,
        maxCenterZ,
        warningDistance,
        warningTimeSeconds,
        damageIntervalTicks,
        distanceDamagePercentPerQuarter,
        BorderParticleSettings.DEFAULTS,
        stages);
  }

  public static BorderSettings from(YamlConfiguration configuration) {
    List<BorderStage> stages = new ArrayList<>();
    for (Map<?, ?> entry : configuration.getMapList("stages")) {
      stages.add(
            new BorderStage(
                number(entry, "size").doubleValue(),
                integer(entry, "wait-seconds"),
                integer(entry, "shrink-seconds"),
                number(entry, "outside-damage-percent").doubleValue()));
    }
    return new BorderSettings(
        requiredNumber(configuration, "initial-center.min-x").doubleValue(),
        requiredNumber(configuration, "initial-center.max-x").doubleValue(),
        requiredNumber(configuration, "initial-center.min-z").doubleValue(),
        requiredNumber(configuration, "initial-center.max-z").doubleValue(),
        requiredInteger(configuration, "warning-distance"),
        requiredInteger(configuration, "warning-time-seconds"),
        requiredInteger(configuration, "damage-interval-ticks"),
        requiredNumber(configuration, "distance-damage-percent-per-quarter").doubleValue(),
        BorderParticleSettings.from(configuration),
        stages);
  }

  private static Number number(Map<?, ?> entry, String key) {
    Object value = entry.get(key);
    if (!(value instanceof Number number)) {
      throw new IllegalArgumentException("border stage '" + key + "' must be a number");
    }
    return number;
  }

  private static int integer(Map<?, ?> entry, String key) {
    double value = number(entry, key).doubleValue();
    if (!Double.isFinite(value)
        || value != Math.rint(value)
        || value < Integer.MIN_VALUE
        || value > Integer.MAX_VALUE) {
      throw new IllegalArgumentException("border stage '" + key + "' must be an integer");
    }
    return (int) value;
  }

  private static Number requiredNumber(YamlConfiguration configuration, String path) {
    Object value = configuration.get(path);
    if (!(value instanceof Number number) || !Double.isFinite(number.doubleValue())) {
      throw new IllegalArgumentException("border value '" + path + "' must be a finite number");
    }
    return number;
  }

  private static int requiredInteger(YamlConfiguration configuration, String path) {
    Number number = requiredNumber(configuration, path);
    if (number.doubleValue() != Math.rint(number.doubleValue())) {
      throw new IllegalArgumentException("border value '" + path + "' must be an integer");
    }
    return number.intValue();
  }

  private static void validateRange(double minimum, double maximum, String name) {
    if (!Double.isFinite(minimum) || !Double.isFinite(maximum) || minimum > maximum) {
      throw new IllegalArgumentException(name + " range must be finite and ordered");
    }
  }

  private static double maximumAbsolute(double first, double second) {
    return Math.max(Math.abs(first), Math.abs(second));
  }
}
