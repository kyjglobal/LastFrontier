package org.plugin.lastfrontier;

import java.util.logging.Level;
import java.util.Random;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;
import org.plugin.lastfrontier.command.LastFrontierCommand;
import org.plugin.lastfrontier.game.GameLifecycle;
import org.plugin.lastfrontier.game.GameManager;
import org.plugin.lastfrontier.game.GameTaskRegistry;
import org.plugin.lastfrontier.participant.ParticipantListener;
import org.plugin.lastfrontier.team.TeamCoordinator;
import org.plugin.lastfrontier.team.TeamSettings;

public final class LastFrontier extends JavaPlugin {

  private GameManager gameManager;
  private TeamCoordinator teamCoordinator;
  private TeamSettings teamSettings;

  @Override
  public void onEnable() {
    try {
      saveDefaultConfig();
      getConfig().options().copyDefaults(true);
      saveConfig();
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
    String worldName = getConfig().getString("game.world", "").trim();
    teamCoordinator = new TeamCoordinator(this, worldName, teamSettings, new Random());
    GameLifecycle lifecycle =
        new GameLifecycle() {
          @Override
          public void onPreparing() {
            getLogger().info("Game state changed to PREPARING.");
            teamCoordinator.prepareGame();
          }

          @Override
          public void onStarted() {
            getLogger().info("Game state changed to RUNNING.");
            teamCoordinator.markRunning();
          }

          @Override
          public void onEnding() {
            getLogger().info("Game state changed to ENDING.");
          }

          @Override
          public void onResetting() {
            getLogger().info("Game state changed to RESETTING.");
            teamCoordinator.resetGame();
          }
        };

    gameManager = new GameManager(taskRegistry, lifecycle);

    PluginCommand command = getCommand("lf");
    if (command == null) {
      throw new IllegalStateException("Command 'lf' is missing from plugin.yml.");
    }

    LastFrontierCommand commandHandler =
        new LastFrontierCommand(this, gameManager, teamCoordinator);
    command.setExecutor(commandHandler);
    command.setTabCompleter(commandHandler);
    getServer()
        .getPluginManager()
        .registerEvents(new ParticipantListener(gameManager, teamCoordinator), this);
  }

  private void validateConfiguration() {
    String worldName = getConfig().getString("game.world", "").trim();
    if (worldName.isEmpty()) {
      throw new IllegalStateException("Configuration value 'game.world' must not be blank.");
    }
    teamSettings = TeamSettings.from(getConfig());
  }
}
