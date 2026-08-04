package org.plugin.lastfrontier.match;

import org.bukkit.configuration.ConfigurationSection;

/** Configurable timing for resolving a finished match. */
public record MatchSettings(int endDelaySeconds) {

  public static final int DEFAULT_END_DELAY_SECONDS = 10;
  public static final int MAX_END_DELAY_SECONDS = 300;

  public MatchSettings {
    if (endDelaySeconds < 0 || endDelaySeconds > MAX_END_DELAY_SECONDS) {
      throw new IllegalArgumentException(
          "game.end-delay-seconds must be between 0 and " + MAX_END_DELAY_SECONDS);
    }
  }

  public static MatchSettings from(ConfigurationSection configuration) {
    return new MatchSettings(
        configuration.getInt("game.end-delay-seconds", DEFAULT_END_DELAY_SECONDS));
  }
}
