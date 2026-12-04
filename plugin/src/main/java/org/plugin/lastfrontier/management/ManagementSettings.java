package org.plugin.lastfrontier.management;

import org.bukkit.configuration.ConfigurationSection;

/** Validated administrator and participant limits for one server. */
public record ManagementSettings(int minimumPlayers, int maximumPlayers, boolean debugEnabled) {

  public static final int DEFAULT_MINIMUM_PLAYERS = 2;
  public static final int DEFAULT_MAXIMUM_PLAYERS = 100;
  public static final int ABSOLUTE_MAXIMUM_PLAYERS = 100;

  public ManagementSettings {
    if (minimumPlayers < 0 || minimumPlayers > ABSOLUTE_MAXIMUM_PLAYERS) {
      throw new IllegalArgumentException("game.min-players must be between 0 and 100");
    }
    if (maximumPlayers < 1 || maximumPlayers > ABSOLUTE_MAXIMUM_PLAYERS) {
      throw new IllegalArgumentException("game.max-players must be between 1 and 100");
    }
    if (minimumPlayers > maximumPlayers) {
      throw new IllegalArgumentException("game.min-players must not exceed game.max-players");
    }
  }

  public static ManagementSettings from(ConfigurationSection configuration) {
    return new ManagementSettings(
        configuration.getInt("game.min-players", DEFAULT_MINIMUM_PLAYERS),
        configuration.getInt("game.max-players", DEFAULT_MAXIMUM_PLAYERS),
        configuration.getBoolean("settings.debug", false));
  }
}
