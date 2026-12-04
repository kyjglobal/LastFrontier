package org.plugin.lastfrontier;

import java.util.logging.Level;
import java.util.Random;
import org.bukkit.Bukkit;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;
import org.plugin.lastfrontier.border.BorderConfigurationLoader;
import org.plugin.lastfrontier.border.BorderCoordinator;
import org.plugin.lastfrontier.border.BorderPoint;
import org.plugin.lastfrontier.border.BorderSettings;
import org.plugin.lastfrontier.command.LastFrontierCommand;
import org.plugin.lastfrontier.combat.CombatCoordinator;
import org.plugin.lastfrontier.combat.CombatListener;
import org.plugin.lastfrontier.combat.CombatSettings;
import org.plugin.lastfrontier.compass.CompassCoordinator;
import org.plugin.lastfrontier.compass.CompassListener;
import org.plugin.lastfrontier.downed.DownedCoordinator;
import org.plugin.lastfrontier.downed.DownedListener;
import org.plugin.lastfrontier.downed.DownedPoseControllerFactory;
import org.plugin.lastfrontier.downed.DownedSettings;
import org.plugin.lastfrontier.game.GameLifecycle;
import org.plugin.lastfrontier.game.GameManager;
import org.plugin.lastfrontier.game.GameTaskRegistry;
import org.plugin.lastfrontier.match.MatchCoordinator;
import org.plugin.lastfrontier.match.MatchListener;
import org.plugin.lastfrontier.match.MatchSettings;
import org.plugin.lastfrontier.match.MatchTimeCoordinator;
import org.plugin.lastfrontier.match.MatchTimeSettings;
import org.plugin.lastfrontier.management.ConfigurationValidator;
import org.plugin.lastfrontier.management.DiagnosticService;
import org.plugin.lastfrontier.management.GameStartValidator;
import org.plugin.lastfrontier.management.ManagementSettings;
import org.plugin.lastfrontier.management.RecoveryCoordinator;
import org.plugin.lastfrontier.loot.LootCrateCoordinator;
import org.plugin.lastfrontier.loot.LootCrateListener;
import org.plugin.lastfrontier.lobby.LobbyCoordinator;
import org.plugin.lastfrontier.lobby.LobbyListener;
import org.plugin.lastfrontier.lobby.LobbyMenu;
import org.plugin.lastfrontier.lobby.LobbyProtectionListener;
import org.plugin.lastfrontier.lobby.LobbyReadyStation;
import org.plugin.lastfrontier.lobby.MatchPlan;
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
import org.plugin.lastfrontier.statistics.CombatStatisticsService;
import org.plugin.lastfrontier.statistics.MatchResultMenu;
import org.plugin.lastfrontier.ui.UiCoordinator;
import org.plugin.lastfrontier.ui.UiListener;
import org.plugin.lastfrontier.ui.UiSettings;
import org.plugin.lastfrontier.world.MatchRegion;
import org.plugin.lastfrontier.world.MatchPortalListener;
import org.plugin.lastfrontier.world.MatchWorldCoordinator;
import org.plugin.lastfrontier.world.WorldRotationSettings;
import org.plugin.lastfrontier.world.WorldRoutingListener;

public final class LastFrontier extends JavaPlugin {

  private GameManager gameManager;
  private TeamCoordinator teamCoordinator;
  private BorderCoordinator borderCoordinator;
  private MatchCoordinator matchCoordinator;
  private MatchTimeCoordinator matchTimeCoordinator;
  private CombatCoordinator combatCoordinator;
  private DownedCoordinator downedCoordinator;
  private UiCoordinator uiCoordinator;
  private SupplyCoordinator supplyCoordinator;
  private CompassCoordinator compassCoordinator;
  private StartingKitService startingKitService;
  private RecoveryCoordinator recoveryCoordinator;
  private LootCrateCoordinator lootCrateCoordinator;
  private DiagnosticService diagnosticService;
  private GameStartValidator gameStartValidator;
  private ParticipantRegistry participantRegistry;
  private TeamSettings teamSettings;
  private BorderSettings borderSettings;
  private MatchSettings matchSettings;
  private MatchTimeSettings matchTimeSettings;
  private CombatSettings combatSettings;
  private DownedSettings downedSettings;
  private UiSettings uiSettings;
  private SupplySettings supplySettings;
  private LootSettings lootSettings;
  private ManagementSettings managementSettings;
  private WorldRotationSettings worldRotationSettings;
  private MatchWorldCoordinator matchWorldCoordinator;
  private LobbyCoordinator lobbyCoordinator;
  private LobbyReadyStation lobbyReadyStation;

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
      getLogger().log(Level.SEVERE, "[LF-BOOT-001] LastFrontier failed to start safely.", exception);
      getServer().getPluginManager().disablePlugin(this);
    }
  }

  @Override
  public void onDisable() {
    if (gameManager != null) {
      try {
        gameManager.shutdown();
      } catch (RuntimeException exception) {
        getLogger().log(
            Level.SEVERE, "[LF-SHUTDOWN-001] LastFrontier cleanup completed with errors.", exception);
      }
    }
    if (downedCoordinator != null) {
      try {
        downedCoordinator.shutdown();
      } catch (RuntimeException exception) {
        getLogger().log(
            Level.WARNING, "Failed to release the downed pose controller cleanly.", exception);
      }
    }
    if (lobbyCoordinator != null) {
      lobbyCoordinator.shutdown();
    }
    if (lobbyReadyStation != null) {
      lobbyReadyStation.shutdown();
    }
    getLogger().info("LastFrontier disabled. Runtime state has been released.");
  }

  private void initializeGameSystems() {
    GameTaskRegistry taskRegistry = new GameTaskRegistry();
    participantRegistry = new ParticipantRegistry();
    CombatStatisticsService combatStatistics = new CombatStatisticsService();
    String worldName = worldRotationSettings.matchWorldName();
    gameStartValidator = new GameStartValidator(worldName, managementSettings);
    teamCoordinator =
        new TeamCoordinator(this, worldName, teamSettings, new Random(), participantRegistry);
    borderCoordinator =
        new BorderCoordinator(
            this, worldName, borderSettings, taskRegistry, participantRegistry, new Random());
    combatCoordinator =
        new CombatCoordinator(
            this, combatSettings, participantRegistry, new Random(), combatStatistics);
    lootCrateCoordinator = new LootCrateCoordinator(this);
    matchCoordinator =
        new MatchCoordinator(
            this, participantRegistry, teamCoordinator, taskRegistry, matchSettings);
    matchTimeCoordinator =
        new MatchTimeCoordinator(
            this, matchTimeSettings, participantRegistry, matchCoordinator, taskRegistry);
    downedCoordinator =
        new DownedCoordinator(
            this,
            downedSettings,
            participantRegistry,
            matchCoordinator,
            combatCoordinator,
            taskRegistry,
            DownedPoseControllerFactory.create(this),
            combatStatistics);
    uiCoordinator =
        new UiCoordinator(
            this,
            borderCoordinator,
            participantRegistry,
            teamCoordinator,
            matchCoordinator,
            matchTimeCoordinator,
            taskRegistry,
            uiSettings);
    uiCoordinator.bindActionBarOverrideProvider(downedCoordinator);
    startingKitService =
        new StartingKitService(new StartingKitRepository(this));
    supplyCoordinator =
        new SupplyCoordinator(
            this,
            worldName,
            supplySettings,
            borderCoordinator,
            taskRegistry,
            participantRegistry,
            new Random());
    compassCoordinator =
        new CompassCoordinator(
            this, worldName, borderCoordinator, supplyCoordinator, participantRegistry);
    borderCoordinator.bindStageChangeListener(compassCoordinator::updateForBorderChange);
    GameLifecycle lifecycle =
        new GameLifecycle() {
          @Override
          public void onPreparing() {
            getLogger().info("Game state changed to PREPARING.");
            MatchPlan matchPlan = lobbyCoordinator.requireActivePlan();
            MatchRegion region = matchWorldCoordinator.prepareNextMatch();
            recoveryCoordinator.beginGame(lobbyCoordinator.activePlayers());
            borderCoordinator.prepareGame(new BorderPoint(region.centerX(), region.centerZ()));
            BorderPoint initialCenter = borderCoordinator.getInitialCenter();
            teamCoordinator.prepareGame(initialCenter.x(), initialCenter.z(), matchPlan);
            borderCoordinator.synchronizeParticipantsNextTick();
            matchTimeCoordinator.prepareGame();
            combatCoordinator.prepareGame();
            lootCrateCoordinator.prepareGame();
            downedCoordinator.prepareGame();
            supplyCoordinator.prepareGame();
            compassCoordinator.prepareGame();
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
            matchTimeCoordinator.startGame();
            downedCoordinator.startGame();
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
            failure =
                runCleanupStep(
                    "LF-RESET-DOWNED", "downed runtime", downedCoordinator::resetGame, failure);
            failure =
                runCleanupStep(
                    "LF-RESET-LOOT-CRATES",
                    "loot crates",
                    lootCrateCoordinator::resetGame,
                    failure);
            failure = runCleanupStep("LF-RESET-UI", "game UI", uiCoordinator::resetGame, failure);
            failure =
                runCleanupStep(
                    "LF-RESET-COMPASS", "compass runtime", compassCoordinator::resetGame, failure);
            failure =
                runCleanupStep(
                    "LF-RESET-SUPPLY", "supply runtime", supplyCoordinator::resetGame, failure);
            failure =
                runCleanupStep(
                    "LF-RESET-MATCH-TIME",
                    "match time runtime",
                    matchTimeCoordinator::resetGame,
                    failure);
            failure =
                runCleanupStep(
                    "LF-RESET-MATCH", "match runtime", matchCoordinator::resetGame, failure);
            failure =
                runCleanupStep(
                    "LF-RESET-COMBAT", "combat runtime", combatCoordinator::resetGame, failure);
            failure =
                runCleanupStep(
                    "LF-RESET-TEAM", "participant and team runtime", teamCoordinator::resetGame, failure);
            failure =
                runCleanupStep(
                    "LF-RESET-BORDER", "world border", borderCoordinator::resetGame, failure);
            failure =
                runCleanupStep(
                    "LF-RESET-LOBBY",
                    "lobby routing",
                    matchWorldCoordinator::returnMatchWorldPlayersToLobby,
                    failure);
            boolean runtimeRestoreSucceeded = failure == null;
            failure =
                runCleanupStep(
                    "LF-RESET-RECOVERY",
                    "durable recovery point",
                    () -> recoveryCoordinator.completeGame(runtimeRestoreSucceeded),
                    failure);
            failure =
                runCleanupStep(
                    "LF-RESET-LOBBY-SESSION",
                    "lobby waiting session",
                    lobbyCoordinator::finishGame,
                    failure);
            if (failure != null) {
              throw failure;
            }
          }
        };

    gameManager = new GameManager(taskRegistry, lifecycle);
    lobbyCoordinator =
        new LobbyCoordinator(this, gameManager, gameStartValidator, teamSettings, new Random());
    MatchResultMenu matchResultMenu = new MatchResultMenu(this, combatStatistics);
    LobbyMenu lobbyMenu = new LobbyMenu(lobbyCoordinator);
    lobbyMenu.bindLastResult(matchResultMenu::hasLastResult, matchResultMenu::openLastResult);
    lobbyReadyStation = new LobbyReadyStation(this, matchWorldCoordinator, lobbyMenu);
    lobbyMenu.bindStationMover(lobbyReadyStation::moveTo);
    matchCoordinator.bindGameManager(gameManager);
    matchCoordinator.bindResultListener(
        outcome -> {
          var snapshot = combatStatistics.finish(outcome);
          uiCoordinator.showResult(outcome);
          matchResultMenu.showAfterTitle(snapshot);
        });
    matchCoordinator.bindEliminationListener(lootCrateCoordinator::handleElimination);
    diagnosticService =
        new DiagnosticService(
            gameManager,
            managementSettings,
            gameStartValidator,
            participantRegistry,
            teamCoordinator,
            borderCoordinator,
            matchCoordinator,
            combatCoordinator,
            downedCoordinator,
            uiCoordinator,
            supplyCoordinator,
            compassCoordinator,
            recoveryCoordinator,
            matchWorldCoordinator);

    PluginCommand command = getCommand("lf");
    if (command == null) {
      throw new IllegalStateException("Command 'lf' is missing from plugin.yml.");
    }

    LastFrontierCommand commandHandler =
        new LastFrontierCommand(
            this,
            gameManager,
            lobbyCoordinator,
            teamCoordinator,
            borderCoordinator,
            matchCoordinator,
            downedCoordinator,
            uiCoordinator,
            supplyCoordinator,
            startingKitService,
            gameStartValidator,
            diagnosticService,
            managementSettings);
    command.setExecutor(commandHandler);
    command.setTabCompleter(commandHandler);
    getServer()
        .getPluginManager()
        .registerEvents(
            new ParticipantListener(
                gameManager, teamCoordinator, recoveryCoordinator, borderCoordinator),
            this);
    getServer()
        .getPluginManager()
        .registerEvents(new WorldRoutingListener(gameManager, matchWorldCoordinator), this);
    getServer().getPluginManager().registerEvents(new LobbyListener(gameManager, lobbyCoordinator), this);
    getServer().getPluginManager().registerEvents(lobbyMenu, this);
    getServer().getPluginManager().registerEvents(matchResultMenu, this);
    getServer().getPluginManager().registerEvents(lobbyReadyStation, this);
    getServer()
        .getPluginManager()
        .registerEvents(new LobbyProtectionListener(matchWorldCoordinator), this);
    getServer()
        .getPluginManager()
        .registerEvents(
            new MatchPortalListener(gameManager, matchWorldCoordinator.matchWorldName()), this);
    getServer().getPluginManager().registerEvents(
        new MatchListener(gameManager, matchCoordinator, combatCoordinator, downedCoordinator), this);
    getServer().getPluginManager().registerEvents(
        new CombatListener(gameManager, combatCoordinator), this);
    getServer().getPluginManager().registerEvents(
        new DownedListener(gameManager, downedCoordinator, combatCoordinator), this);
    getServer().getPluginManager().registerEvents(
        new LootCrateListener(lootCrateCoordinator), this);
    getServer().getPluginManager().registerEvents(
        new UiListener(gameManager, uiCoordinator), this);
    getServer().getPluginManager().registerEvents(
        new CompassListener(gameManager, participantRegistry, compassCoordinator), this);
    getServer().getPluginManager().registerEvents(
        new BlockDropListener(
            this, gameManager, participantRegistry, lootSettings, taskRegistry, new Random()),
        this);
    getServer().getPluginManager().registerEvents(
        new StartingKitListener(this, startingKitService), this);
    matchWorldCoordinator.returnOnlinePlayersToLobby();
    lobbyReadyStation.initialize();
  }

  private void validateConfiguration() {
    try {
      ConfigurationValidator.validateMain(getConfig());
      worldRotationSettings = WorldRotationSettings.from(getConfig());
      matchWorldCoordinator = new MatchWorldCoordinator(this, worldRotationSettings);
      matchWorldCoordinator.initialize();
      String worldName = worldRotationSettings.matchWorldName();
      if (getServer().getWorld(worldName) == null) {
        throw new IllegalStateException("Configured game world is not loaded: " + worldName);
      }
      managementSettings = ManagementSettings.from(getConfig());
      teamSettings = TeamSettings.from(getConfig());
      matchSettings = MatchSettings.from(getConfig());
      matchTimeSettings = MatchTimeSettings.from(getConfig());
      combatSettings = CombatSettings.from(getConfig());
      downedSettings = DownedSettings.from(getConfig());
      uiSettings = UiSettings.from(getConfig());
      recoveryCoordinator =
          new RecoveryCoordinator(this, worldName, worldRotationSettings.lobbyWorldName());
      recoveryCoordinator.initialize();
      borderSettings = BorderConfigurationLoader.load(this);
      if (borderSettings.stages().get(0).size() > worldRotationSettings.regionSize()) {
        throw new IllegalStateException(
            "The first border size must not exceed worlds.match.region-size.");
      }
      supplySettings = ResourceConfigurationLoader.loadSupply(this);
      lootSettings = ResourceConfigurationLoader.loadLoot(this);
    } catch (RuntimeException exception) {
      getLogger().log(
          Level.SEVERE,
          "[LF-CONFIG-001] Configuration validation failed: " + exception.getMessage(),
          exception);
      throw exception;
    }
  }

  private RuntimeException runCleanupStep(
      String code, String component, Runnable action, RuntimeException previousFailure) {
    try {
      action.run();
      return previousFailure;
    } catch (RuntimeException exception) {
      getLogger().log(
          Level.SEVERE,
          '[' + code + "] Failed to reset " + component + "; remaining cleanup will continue.",
          exception);
      if (previousFailure == null) {
        return exception;
      }
      previousFailure.addSuppressed(exception);
      return previousFailure;
    }
  }
}
