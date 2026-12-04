package org.plugin.lastfrontier.ui;

import org.bukkit.configuration.file.FileConfiguration;

/** Validated feature switches and refresh timing for the in-game UI. */
public record UiSettings(
    int updateTicks,
    boolean actionBarEnabled,
    boolean scoreboardEnabled,
    boolean nextBorderWarningEnabled,
    int borderDangerWarningIntervalTicks) {

  public static final int DEFAULT_UPDATE_TICKS = 10;
  public static final int DEFAULT_BORDER_DANGER_WARNING_INTERVAL_TICKS = 100;

  public UiSettings {
    if (updateTicks < 1 || updateTicks > 100) {
      throw new IllegalArgumentException("ui.update-ticks must be between 1 and 100");
    }
    if (borderDangerWarningIntervalTicks < 1 || borderDangerWarningIntervalTicks > 1_200) {
      throw new IllegalArgumentException(
          "ui.border-danger-warning-interval-ticks must be between 1 and 1200");
    }
    if (borderDangerWarningIntervalTicks < updateTicks) {
      throw new IllegalArgumentException(
          "ui.border-danger-warning-interval-ticks must be at least ui.update-ticks");
    }
  }

  public static UiSettings from(FileConfiguration configuration) {
    return new UiSettings(
        configuration.getInt("ui.update-ticks", DEFAULT_UPDATE_TICKS),
        configuration.getBoolean("ui.action-bar-enabled", true),
        configuration.getBoolean("ui.scoreboard-enabled", true),
        configuration.getBoolean("ui.next-border-warning-enabled", true),
        configuration.getInt(
            "ui.border-danger-warning-interval-ticks",
            DEFAULT_BORDER_DANGER_WARNING_INTERVAL_TICKS));
  }

  public boolean anyEnabled() {
    return actionBarEnabled || scoreboardEnabled;
  }
}
