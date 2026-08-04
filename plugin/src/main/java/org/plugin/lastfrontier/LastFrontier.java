package org.plugin.lastfrontier;

import java.util.logging.Level;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;
import org.plugin.lastfrontier.command.LastFrontierCommand;
import org.plugin.lastfrontier.game.GameLifecycle;
import org.plugin.lastfrontier.game.GameManager;
import org.plugin.lastfrontier.game.GameTaskRegistry;

public final class LastFrontier extends JavaPlugin {

  private GameManager gameManager;

  @Override
  public void onEnable() {
    try {
      saveDefaultConfig();
      validateConfiguration();
      initializeGameSystems();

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
    if (gameManager != null) {
      try {
        gameManager.shutdown();
      } catch (RuntimeException exception) {
        getLogger().log(Level.SEVERE, "LastFrontier cleanup completed with errors.", exception);
      }
    }
    getLogger().info("LastFrontier disabled. Runtime state has been released.");
  }

  private void initializeGameSystems() {
    GameTaskRegistry taskRegistry = new GameTaskRegistry();
    GameLifecycle lifecycle =
        new GameLifecycle() {
          @Override
          public void onPreparing() {
            getLogger().info("Game state changed to PREPARING.");
          }

          @Override
          public void onStarted() {
            getLogger().info("Game state changed to RUNNING.");
          }

          @Override
          public void onEnding() {
            getLogger().info("Game state changed to ENDING.");
          }

          @Override
          public void onResetting() {
            getLogger().info("Game state changed to RESETTING.");
          }
        };

    gameManager = new GameManager(taskRegistry, lifecycle);

    PluginCommand command = getCommand("lf");
    if (command == null) {
      throw new IllegalStateException("Command 'lf' is missing from plugin.yml.");
    }

    LastFrontierCommand commandHandler = new LastFrontierCommand(this, gameManager);
    command.setExecutor(commandHandler);
    command.setTabCompleter(commandHandler);
  }

  private void validateConfiguration() {
    String worldName = getConfig().getString("game.world", "").trim();
    if (worldName.isEmpty()) {
      throw new IllegalStateException("Configuration value 'game.world' must not be blank.");
    }
  }
}
