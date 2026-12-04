package org.plugin.lastfrontier.resource;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;

/** Validated supply schedule, placement attempts and chest loot entries. */
public record SupplySettings(
    boolean enabled,
    int initialDelaySeconds,
    int intervalSeconds,
    int locationAttempts,
    double borderMargin,
    SupplySignalSettings signal,
    List<SupplyLootEntry> items) {

  public SupplySettings {
    if (initialDelaySeconds < 0 || initialDelaySeconds > 86_400) {
      throw new IllegalArgumentException("supply initial delay must be between 0 and 86400 seconds");
    }
    if (intervalSeconds < 1 || intervalSeconds > 86_400) {
      throw new IllegalArgumentException("supply interval must be between 1 and 86400 seconds");
    }
    if (locationAttempts < 1 || locationAttempts > 1_000) {
      throw new IllegalArgumentException("supply location attempts must be between 1 and 1000");
    }
    if (!Double.isFinite(borderMargin) || borderMargin < 0.0) {
      throw new IllegalArgumentException("supply border margin must be finite and non-negative");
    }
    if (signal == null) {
      throw new IllegalArgumentException("supply signal settings must not be null");
    }
    items = List.copyOf(items);
    Set<Integer> slots = new HashSet<>();
    for (SupplyLootEntry item : items) {
      if (!slots.add(item.slot())) {
        throw new IllegalArgumentException("supply item slots must not be duplicated");
      }
    }
  }

  public static SupplySettings from(YamlConfiguration configuration) {
    List<SupplyLootEntry> items =
        configuration.getMapList("items").stream().map(SupplySettings::item).toList();
    return new SupplySettings(
        requiredBoolean(configuration, "enabled"),
        requiredInteger(configuration, "initial-delay-seconds"),
        requiredInteger(configuration, "interval-seconds"),
        requiredInteger(configuration, "location-attempts"),
        requiredNumber(configuration, "border-margin").doubleValue(),
        SupplySignalSettings.from(configuration),
        items);
  }

  private static SupplyLootEntry item(Map<?, ?> values) {
    int slot = integer(values, "slot");
    Material material = material(values, "material");
    AmountRange range = new AmountRange(integer(values, "min"), integer(values, "max"));
    return new SupplyLootEntry(slot, material, range);
  }

  static int integer(Map<?, ?> values, String key) {
    Object value = values.get(key);
    double numericValue = value instanceof Number number ? number.doubleValue() : Double.NaN;
    if (!(value instanceof Number number)
        || !Double.isFinite(numericValue)
        || numericValue != Math.rint(numericValue)
        || numericValue < Integer.MIN_VALUE
        || numericValue > Integer.MAX_VALUE) {
      throw new IllegalArgumentException("configuration value '" + key + "' must be an integer");
    }
    return number.intValue();
  }

  static Material material(Map<?, ?> values, String key) {
    Object value = values.get(key);
    Material material = value instanceof String text ? Material.matchMaterial(text) : null;
    if (material == null) {
      throw new IllegalArgumentException("unknown material in configuration: " + value);
    }
    return material;
  }

  private static boolean requiredBoolean(YamlConfiguration configuration, String path) {
    Object value = configuration.get(path);
    if (!(value instanceof Boolean result)) {
      throw new IllegalArgumentException("configuration value '" + path + "' must be a boolean");
    }
    return result;
  }

  private static Number requiredNumber(YamlConfiguration configuration, String path) {
    Object value = configuration.get(path);
    if (!(value instanceof Number number) || !Double.isFinite(number.doubleValue())) {
      throw new IllegalArgumentException(
          "configuration value '" + path + "' must be a finite number");
    }
    return number;
  }

  private static int requiredInteger(YamlConfiguration configuration, String path) {
    Number number = requiredNumber(configuration, path);
    if (number.doubleValue() != Math.rint(number.doubleValue())) {
      throw new IllegalArgumentException("configuration value '" + path + "' must be an integer");
    }
    return number.intValue();
  }
}
