package org.plugin.lastfrontier.world;

import java.nio.file.Path;
import org.bukkit.configuration.ConfigurationSection;

/** Validated lobby, match-world and region-rotation settings. */
public record WorldRotationSettings(
    String lobbyWorldName,
    String matchWorldName,
    double regionSize,
    int regionSpacing,
    int matchesBeforeReset) {

  public WorldRotationSettings {
    lobbyWorldName = validateWorldName(lobbyWorldName, "lobby world");
    matchWorldName = validateWorldName(matchWorldName, "match world");
    if (lobbyWorldName.equalsIgnoreCase(matchWorldName)) {
      throw new IllegalArgumentException("lobby and match world names must be different");
    }
    if (!Double.isFinite(regionSize) || regionSize < 1.0 || regionSize > 59_999_968.0) {
      throw new IllegalArgumentException("match region size must be between 1 and 59999968");
    }
    if (regionSpacing < Math.ceil(regionSize) || regionSpacing > 10_000_000) {
      throw new IllegalArgumentException(
          "match region spacing must be at least the region size and at most 10000000");
    }
    if (matchesBeforeReset < 1 || matchesBeforeReset > 10_000) {
      throw new IllegalArgumentException("matches before reset must be between 1 and 10000");
    }
  }

  public static WorldRotationSettings from(ConfigurationSection configuration) {
    return new WorldRotationSettings(
        requiredString(configuration, "worlds.lobby.name"),
        requiredString(configuration, "game.world"),
        requiredNumber(configuration, "worlds.match.region-size").doubleValue(),
        requiredInteger(configuration, "worlds.match.region-spacing"),
        requiredInteger(configuration, "worlds.match.matches-before-reset"));
  }

  static Path resolveDirectWorldFolder(Path worldContainer, String worldName) {
    Path container = worldContainer.toAbsolutePath().normalize();
    String validatedName = validateWorldName(worldName, "world");
    Path result = container.resolve(validatedName).normalize();
    if (!container.equals(result.getParent())) {
      throw new IllegalArgumentException("world folder must be a direct child of the server folder");
    }
    return result;
  }

  private static String validateWorldName(String value, String description) {
    if (value == null || value.isBlank()) {
      throw new IllegalArgumentException(description + " name must not be blank");
    }
    String result = value.trim();
    Path path;
    try {
      path = Path.of(result);
    } catch (RuntimeException exception) {
      throw new IllegalArgumentException(description + " name is invalid", exception);
    }
    if (path.isAbsolute()
        || path.getNameCount() != 1
        || result.equals(".")
        || result.equals("..")
        || result.contains("/")
        || result.contains("\\")) {
      throw new IllegalArgumentException(description + " name must be a simple folder name");
    }
    return result;
  }

  private static String requiredString(ConfigurationSection configuration, String path) {
    Object value = configuration.get(path);
    if (!(value instanceof String text) || text.isBlank()) {
      throw new IllegalArgumentException("configuration value '" + path + "' must be a string");
    }
    return text;
  }

  private static Number requiredNumber(ConfigurationSection configuration, String path) {
    Object value = configuration.get(path);
    if (!(value instanceof Number number) || !Double.isFinite(number.doubleValue())) {
      throw new IllegalArgumentException("configuration value '" + path + "' must be a number");
    }
    return number;
  }

  private static int requiredInteger(ConfigurationSection configuration, String path) {
    Number number = requiredNumber(configuration, path);
    if (number.doubleValue() != Math.rint(number.doubleValue())) {
      throw new IllegalArgumentException("configuration value '" + path + "' must be an integer");
    }
    return number.intValue();
  }
}
