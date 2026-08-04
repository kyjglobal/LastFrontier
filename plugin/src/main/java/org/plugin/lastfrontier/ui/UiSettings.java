package org.plugin.lastfrontier.ui;

import org.bukkit.configuration.file.FileConfiguration;

/** Validated feature switches and refresh timing for the in-game UI. */
public record UiSettings(
    int updateTicks,
    boolean actionBarEnabled,
    boolean bossBarEnabled,
    boolean scoreboardEnabled,
    boolean nextBorderWarningEnabled) {

  public static final int DEFAULT_UPDATE_TICKS = 10;

  public UiSettings {
    if (updateTicks < 1 || updateTicks > 100) {
      throw new IllegalArgumentException("ui.update-ticks must be between 1 and 100");
    }
  }

  public static UiSettings from(FileConfiguration configuration) {
    return new UiSettings(
        configuration.getInt("ui.update-ticks", DEFAULT_UPDATE_TICKS),
        configuration.getBoolean("ui.action-bar-enabled", true),
        configuration.getBoolean("ui.boss-bar-enabled", true),
        configuration.getBoolean("ui.scoreboard-enabled", true),
        configuration.getBoolean("ui.next-border-warning-enabled", true));
  }

  public boolean anyEnabled() {
    return actionBarEnabled || bossBarEnabled || scoreboardEnabled;
  }
}
