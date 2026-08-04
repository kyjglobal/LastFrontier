package org.plugin.lastfrontier;

import java.util.logging.Level;
import java.util.Random;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;
import org.plugin.lastfrontier.border.BorderConfigurationLoader;
import org.plugin.lastfrontier.border.BorderCoordinator;
import org.plugin.lastfrontier.border.BorderPoint;
import org.plugin.lastfrontier.border.BorderSettings;
import org.plugin.lastfrontier.command.LastFrontierCommand;
import org.plugin.lastfrontier.game.GameLifecycle;
import org.plugin.lastfrontier.game.GameManager;
import org.plugin.lastfrontier.game.GameTaskRegistry;
import org.plugin.lastfrontier.match.MatchCoordinator;
import org.plugin.lastfrontier.match.MatchListener;
import org.plugin.lastfrontier.match.MatchSettings;
import org.plugin.lastfrontier.participant.ParticipantListener;
import org.plugin.lastfrontier.participant.ParticipantRegistry;
import org.plugin.lastfrontier.resource.BlockDropListener;
import org.plugin.lastfrontier.resource.LootSettings;
import org.plugin.lastfrontier.resource.ResourceConfigurationLoader;
import org.plugin.lastfrontier.resource.StartingKitListener;
import org.plugin.lastfrontier.resource.StartingKitRepository;
import org.plugin.lastfrontier.resource.StartingKitService;
import org.plugin.lastfrontier.resource.SupplyCoordinator;
import org.plugin.lastfrontier.resource.SupplySettings;
import org.plugin.lastfrontier.team.TeamCoordinator;
import org.plugin.lastfrontier.team.TeamSettings;
import org.plugin.lastfrontier.ui.UiCoordinator;
import org.plugin.lastfrontier.ui.UiListener;
import org.plugin.lastfrontier.ui.UiSettings;

public final class LastFrontier extends JavaPlugin {

  private GameManager gameManager;
  private TeamCoordinator teamCoordinator;
  private BorderCoordinator borderCoordinator;
  private MatchCoordinator matchCoordinator;
  private UiCoordinator uiCoordinator;
  private SupplyCoordinator supplyCoordinator;
  private StartingKitService startingKitService;
  private TeamSettings teamSettings;
  private BorderSettings borderSettings;
  private MatchSettings matchSettings;
  private UiSettings uiSettings;
  private SupplySettings supplySettings;
  private LootSettings lootSettings;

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
    ParticipantRegistry participantRegistry = new ParticipantRegistry();
    String worldName = getConfig().getString("game.world", "").trim();
    teamCoordinator =
        new TeamCoordinator(this, worldName, teamSettings, new Random(), participantRegistry);
    borderCoordinator =
        new BorderCoordinator(this, worldName, borderSettings, taskRegistry, new Random());
    matchCoordinator =
        new MatchCoordinator(
            this, participantRegistry, teamCoordinator, taskRegistry, matchSettings);
    uiCoordinator =
        new UiCoordinator(
            this,
            borderCoordinator,
            participantRegistry,
            teamCoordinator,
            matchCoordinator,
            taskRegistry,
            uiSettings);
    startingKitService =
        new StartingKitService(new StartingKitRepository(this));
    supplyCoordinator =
        new SupplyCoordinator(
            this,
            worldName,
            supplySettings,
            borderCoordinator,
            taskRegistry,
            new Random());
    GameLifecycle lifecycle =
        new GameLifecycle() {
          @Override
          public void onPreparing() {
            getLogger().info("Game state changed to PREPARING.");
            borderCoordinator.prepareGame();
            BorderPoint initialCenter = borderCoordinator.getInitialCenter();
            teamCoordinator.prepareGame(initialCenter.x(), initialCenter.z());
            supplyCoordinator.prepareGame();
            int kitRecipients = startingKitService.giveToInitialParticipants(participantRegistry);
            getLogger().info(
                "Granted "
                    + startingKitService.itemCount()
                    + " configured starting-kit slots to "
                    + kitRecipients
                    + " participants.");
            uiCoordinator.prepareGame();
          }

          @Override
          public void onStarted() {
            getLogger().info("Game state changed to RUNNING.");
            teamCoordinator.markRunning();
            matchCoordinator.startGame();
            borderCoordinator.startGame();
            supplyCoordinator.startGame();
            uiCoordinator.startGame();
          }

          @Override
          public void onEnding() {
            getLogger().info("Game state changed to ENDING.");
          }

          @Override
          public void onResetting() {
            getLogger().info("Game state changed to RESETTING.");
            RuntimeException failure = null;
            try {
              uiCoordinator.resetGame();
            } catch (RuntimeException exception) {
              failure = exception;
            }
            try {
              supplyCoordinator.resetGame();
            } catch (RuntimeException exception) {
              if (failure == null) {
                failure = exception;
              } else {
                failure.addSuppressed(exception);
              }
            }
            try {
              matchCoordinator.resetGame();
            } catch (RuntimeException exception) {
              if (failure == null) {
                failure = exception;
              } else {
                failure.addSuppressed(exception);
              }
            }
            try {
              teamCoordinator.resetGame();
            } catch (RuntimeException exception) {
              if (failure == null) {
                failure = exception;
              } else {
                failure.addSuppressed(exception);
              }
            }
            try {
              borderCoordinator.resetGame();
            } catch (RuntimeException exception) {
              if (failure == null) {
                failure = exception;
              } else {
                failure.addSuppressed(exception);
              }
            }
            if (failure != null) {
              throw failure;
            }
          }
        };

    gameManager = new GameManager(taskRegistry, lifecycle);
    matchCoordinator.bindGameManager(gameManager);
    matchCoordinator.bindResultListener(uiCoordinator::showResult);

    PluginCommand command = getCommand("lf");
    if (command == null) {
      throw new IllegalStateException("Command 'lf' is missing from plugin.yml.");
    }

    LastFrontierCommand commandHandler =
        new LastFrontierCommand(
            this,
            gameManager,
            teamCoordinator,
            borderCoordinator,
            matchCoordinator,
            uiCoordinator,
            supplyCoordinator,
            startingKitService);
    command.setExecutor(commandHandler);
    command.setTabCompleter(commandHandler);
    getServer()
        .getPluginManager()
        .registerEvents(new ParticipantListener(gameManager, teamCoordinator), this);
    getServer().getPluginManager().registerEvents(
        new MatchListener(gameManager, matchCoordinator), this);
    getServer().getPluginManager().registerEvents(
        new UiListener(gameManager, uiCoordinator), this);
    getServer().getPluginManager().registerEvents(
        new BlockDropListener(gameManager, participantRegistry, lootSettings, new Random()), this);
    getServer().getPluginManager().registerEvents(
        new StartingKitListener(this, startingKitService), this);
  }

  private void validateConfiguration() {
    String worldName = getConfig().getString("game.world", "").trim();
    if (worldName.isEmpty()) {
      throw new IllegalStateException("Configuration value 'game.world' must not be blank.");
    }
    teamSettings = TeamSettings.from(getConfig());
    matchSettings = MatchSettings.from(getConfig());
    uiSettings = UiSettings.from(getConfig());
    borderSettings = BorderConfigurationLoader.load(this);
    supplySettings = ResourceConfigurationLoader.loadSupply(this);
    lootSettings = ResourceConfigurationLoader.loadLoot(this);
  }
}
