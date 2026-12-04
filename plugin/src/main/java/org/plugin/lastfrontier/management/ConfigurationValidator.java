package org.plugin.lastfrontier.management;

import java.util.List;
import org.bukkit.configuration.ConfigurationSection;

/** Rejects wrong YAML value types before Bukkit's permissive getters can coerce them. */
public final class ConfigurationValidator {

  private ConfigurationValidator() {}

  public static void validateMain(ConfigurationSection configuration) {
    requireBoolean(configuration, "settings.debug");
    requireString(configuration, "game.world");
    requireString(configuration, "worlds.lobby.name");
    requireNumber(configuration, "worlds.match.region-size");
    requireInteger(configuration, "worlds.match.region-spacing");
    requireInteger(configuration, "worlds.match.matches-before-reset");
    requireInteger(configuration, "lobby.countdown-seconds");
    requireInteger(configuration, "game.end-delay-seconds");
    requireInteger(configuration, "game.maximum-duration-seconds");
    requireBoolean(configuration, "game.sudden-death.enabled");
    requireInteger(configuration, "game.sudden-death.start-at-seconds");
    requireInteger(configuration, "game.sudden-death.damage-interval-ticks");
    requireInteger(configuration, "game.min-players");
    requireInteger(configuration, "game.max-players");
    requireInteger(configuration, "teams.count");
    requireInteger(configuration, "teams.starting-experience-levels");
    requireBoolean(configuration, "teams.friendly-fire");
    for (String path :
        List.of(
            "teams.spawn.center-x",
            "teams.spawn.center-z",
            "teams.spawn.radius",
            "teams.spawn.angle-offset-degrees")) {
      requireNumber(configuration, path);
    }
    requireInteger(configuration, "teams.spawn.safe-search-radius");
    requireInteger(configuration, "teams.spawn.vertical-clearance");
    requireInteger(configuration, "ui.update-ticks");
    requireBoolean(configuration, "ui.action-bar-enabled");
    requireBoolean(configuration, "ui.scoreboard-enabled");
    requireBoolean(configuration, "ui.next-border-warning-enabled");
    requireInteger(configuration, "ui.border-danger-warning-interval-ticks");
    requireNumber(configuration, "combat.non-player-damage-multiplier");
    requireNumber(configuration, "combat.maximum-health-multiplier");
    requireInteger(configuration, "combat.kill-rewards.gunpowder.minimum");
    requireInteger(configuration, "combat.kill-rewards.gunpowder.maximum");
    requireNumber(configuration, "combat.kill-rewards.amethyst-shard-chance");
    requireInteger(configuration, "downed.survival-seconds");
    requireInteger(configuration, "downed.survival-stack-penalty-seconds");
    requireInteger(configuration, "downed.minimum-survival-seconds");
    requireInteger(configuration, "downed.revive-duration-seconds");
    requireNumber(configuration, "downed.revive-range-blocks");
    requireNumber(configuration, "downed.revive-health-ratio");
    requireInteger(configuration, "downed.update-ticks");
  }

  private static void requireString(ConfigurationSection configuration, String path) {
    Object value = required(configuration, path);
    if (!(value instanceof String)) {
      throw wrongType(path, "a string", value);
    }
  }

  private static void requireBoolean(ConfigurationSection configuration, String path) {
    Object value = required(configuration, path);
    if (!(value instanceof Boolean)) {
      throw wrongType(path, "a boolean", value);
    }
  }

  private static void requireNumber(ConfigurationSection configuration, String path) {
    Object value = required(configuration, path);
    if (!(value instanceof Number number) || !Double.isFinite(number.doubleValue())) {
      throw wrongType(path, "a finite number", value);
    }
  }

  private static void requireInteger(ConfigurationSection configuration, String path) {
    Object value = required(configuration, path);
    if (!(value instanceof Number number)
        || !Double.isFinite(number.doubleValue())
        || number.doubleValue() != Math.rint(number.doubleValue())) {
      throw wrongType(path, "an integer", value);
    }
  }

  private static Object required(ConfigurationSection configuration, String path) {
    Object value = configuration.get(path);
    if (value == null) {
      throw new IllegalArgumentException("missing required configuration value '" + path + "'");
    }
    return value;
  }

  private static IllegalArgumentException wrongType(String path, String expected, Object value) {
    String actual = value == null ? "null" : value.getClass().getSimpleName();
    return new IllegalArgumentException(
        "configuration value '" + path + "' must be " + expected + " (was " + actual + ")");
  }
}
