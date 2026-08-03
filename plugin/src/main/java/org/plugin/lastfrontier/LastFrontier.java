package org.plugin.lastfrontier;

import java.util.logging.Level;
import org.bukkit.plugin.java.JavaPlugin;

public final class LastFrontier extends JavaPlugin {

  @Override
  public void onEnable() {
    try {
      saveDefaultConfig();
      validateConfiguration();

      getLogger().info(
          "LastFrontier " + getDescription().getVersion()
              + " enabled on " + getServer().getName()
              + " (Bukkit " + getServer().getBukkitVersion() + ").");
    } catch (RuntimeException exception) {
      getLogger().log(Level.SEVERE, "LastFrontier failed to start safely.", exception);
      getServer().getPluginManager().disablePlugin(this);
    }
  }

  @Override
  public void onDisable() {
    getLogger().info("LastFrontier disabled. Runtime state has been released.");
  }

  private void validateConfiguration() {
    String worldName = getConfig().getString("game.world", "").trim();
    if (worldName.isEmpty()) {
      throw new IllegalStateException("Configuration value 'game.world' must not be blank.");
    }
  }
}
