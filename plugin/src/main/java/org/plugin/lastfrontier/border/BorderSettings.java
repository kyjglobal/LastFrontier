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
    double damageBuffer,
    double damageAmount,
    List<BorderStage> stages) {

  public BorderSettings {
    validateRange(minCenterX, maxCenterX, "initial-center X");
    validateRange(minCenterZ, maxCenterZ, "initial-center Z");
    if (warningDistance < 0 || warningTimeSeconds < 0) {
      throw new IllegalArgumentException("border warning values must not be negative");
    }
    if (!Double.isFinite(damageBuffer) || damageBuffer < 0.0) {
      throw new IllegalArgumentException("border damage-buffer must be finite and non-negative");
    }
    if (!Double.isFinite(damageAmount) || damageAmount < 0.0) {
      throw new IllegalArgumentException("border damage-amount must be finite and non-negative");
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

  public static BorderSettings from(YamlConfiguration configuration) {
    List<BorderStage> stages = new ArrayList<>();
    for (Map<?, ?> entry : configuration.getMapList("stages")) {
      stages.add(
          new BorderStage(
              number(entry, "size").doubleValue(),
              integer(entry, "wait-seconds"),
              integer(entry, "shrink-seconds")));
    }
    return new BorderSettings(
        configuration.getDouble("initial-center.min-x"),
        configuration.getDouble("initial-center.max-x"),
        configuration.getDouble("initial-center.min-z"),
        configuration.getDouble("initial-center.max-z"),
        configuration.getInt("warning-distance", 5),
        configuration.getInt("warning-time-seconds", 15),
        configuration.getDouble("damage-buffer", 5.0),
        configuration.getDouble("damage-amount", 0.2),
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

  private static void validateRange(double minimum, double maximum, String name) {
    if (!Double.isFinite(minimum) || !Double.isFinite(maximum) || minimum > maximum) {
      throw new IllegalArgumentException(name + " range must be finite and ordered");
    }
  }

  private static double maximumAbsolute(double first, double second) {
    return Math.max(Math.abs(first), Math.abs(second));
  }
}
