package org.plugin.lastfrontier.team;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import java.util.UUID;
import java.util.logging.Logger;
import java.util.stream.Collectors;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.ScoreboardManager;
import org.bukkit.scoreboard.Team;
import org.bukkit.util.Vector;
import org.plugin.lastfrontier.participant.Participant;
import org.plugin.lastfrontier.participant.ParticipantRegistry;
import org.plugin.lastfrontier.participant.ParticipantState;
import org.plugin.lastfrontier.participant.PlayerSnapshot;

/** Connects pure allocation and spawn calculations to Bukkit players and scoreboards. */
public final class TeamCoordinator {

  private static final List<ChatColor> TEAM_COLORS =
      List.of(
          ChatColor.RED,
          ChatColor.BLUE,
          ChatColor.GREEN,
          ChatColor.YELLOW,
          ChatColor.AQUA,
          ChatColor.LIGHT_PURPLE,
          ChatColor.GOLD,
          ChatColor.DARK_AQUA,
          ChatColor.DARK_GREEN,
          ChatColor.DARK_PURPLE,
          ChatColor.DARK_RED,
          ChatColor.DARK_BLUE,
          ChatColor.WHITE,
          ChatColor.GRAY,
          ChatColor.DARK_GRAY,
          ChatColor.BLACK);

  private final JavaPlugin plugin;
  private final Logger logger;
  private final String worldName;
  private final TeamSettings settings;
  private final ParticipantRegistry participants;
  private final BalancedTeamAllocator allocator = new BalancedTeamAllocator();
  private final SpawnPointCalculator spawnPointCalculator = new SpawnPointCalculator();
  private final SafeSpawnFinder safeSpawnFinder = new SafeSpawnFinder();
  private final Random random;
  private final Map<UUID, PlayerSnapshot> snapshots = new HashMap<>();
  private final Map<UUID, PlayerSnapshot> pendingRestores = new HashMap<>();
  private final Map<Integer, Team> scoreboardTeams = new LinkedHashMap<>();
  private final Map<Integer, Location> teamSpawns = new LinkedHashMap<>();
  private Scoreboard gameScoreboard;
  private boolean prepared;

  public TeamCoordinator(
      JavaPlugin plugin, String worldName, TeamSettings settings, Random random) {
    this(plugin, worldName, settings, random, new ParticipantRegistry());
  }

  public TeamCoordinator(
      JavaPlugin plugin,
      String worldName,
      TeamSettings settings,
      Random random,
      ParticipantRegistry participants) {
    this.plugin = Objects.requireNonNull(plugin, "plugin");
    this.logger = plugin.getLogger();
    this.worldName = Objects.requireNonNull(worldName, "worldName");
    this.settings = Objects.requireNonNull(settings, "settings");
    this.random = Objects.requireNonNull(random, "random");
    this.participants = Objects.requireNonNull(participants, "participants");
  }

  public void prepareGame() {
    prepareGame(settings.centerX(), settings.centerZ());
  }

  public void prepareGame(double centerX, double centerZ) {
    if (prepared) {
      throw new IllegalStateException("Team runtime is already prepared");
    }

    World world = Bukkit.getWorld(worldName);
    if (world == null) {
      throw new IllegalStateException("Configured game world is not loaded: " + worldName);
    }

    Map<Integer, Location> resolvedSpawns = resolveSpawns(world, centerX, centerZ);
    List<Player> onlinePlayers = new ArrayList<>(Bukkit.getOnlinePlayers());
    onlinePlayers.sort(Comparator.comparing(Player::getUniqueId));

    for (Player player : onlinePlayers) {
      applyPendingRestore(player);
      snapshots.put(player.getUniqueId(), PlayerSnapshot.capture(player));
    }

    prepared = true;
    teamSpawns.putAll(resolvedSpawns);
    createScoreboard();

    Map<Integer, List<Player>> allocation =
        allocator.allocate(onlinePlayers, settings.teamCount(), random);
    for (Map.Entry<Integer, List<Player>> entry : allocation.entrySet()) {
      for (Player player : entry.getValue()) {
        preparePlayer(player, entry.getKey());
      }
    }

    logger.info(
        "Prepared "
            + participants.size()
            + " participants across "
            + settings.teamCount()
            + " teams. "
            + spawnSummary());
  }

  public void markRunning() {
    logger.info("Participant and team runtime is active. " + rosterSummary());
  }

  public void resetGame() {
    RuntimeException failure = null;
    for (Map.Entry<UUID, PlayerSnapshot> entry : new ArrayList<>(snapshots.entrySet())) {
      Player player = Bukkit.getPlayer(entry.getKey());
      if (player == null || !player.isOnline()) {
        pendingRestores.put(entry.getKey(), entry.getValue());
        continue;
      }
      try {
        entry.getValue().restore(player);
      } catch (RuntimeException exception) {
        failure = appendFailure(failure, exception);
      }
    }

    for (Team team : new ArrayList<>(scoreboardTeams.values())) {
      try {
        team.unregister();
      } catch (IllegalStateException ignored) {
        // Already unregistered by another cleanup path.
      } catch (RuntimeException exception) {
        failure = appendFailure(failure, exception);
      }
    }

    snapshots.clear();
    scoreboardTeams.clear();
    teamSpawns.clear();
    participants.clear();
    gameScoreboard = null;
    prepared = false;
    logger.info("Participant and team runtime was reset; online player state was restored.");

    if (failure != null) {
      throw failure;
    }
  }

  public void handleJoin(Player player, boolean gameActive) {
    applyPendingRestore(player);
    if (!gameActive || !prepared) {
      return;
    }

    participants
        .reconnect(player.getUniqueId(), player.getName())
        .ifPresentOrElse(
            participant -> reconnectParticipant(player, participant),
            () -> registerLateSpectator(player));
  }

  public void handleQuit(Player player, boolean gameActive) {
    if (!gameActive || !prepared) {
      return;
    }
    participants.find(player.getUniqueId()).ifPresent(participant -> removeTeamEntry(participant));
    participants.markDisconnected(player.getUniqueId());
  }

  public int getParticipantCount() {
    return participants.size();
  }

  public int getActiveTeamCount() {
    return prepared ? scoreboardTeams.size() : 0;
  }

  public Scoreboard getGameScoreboard() {
    if (!prepared || gameScoreboard == null) {
      throw new IllegalStateException("Game scoreboard is not prepared");
    }
    return gameScoreboard;
  }

  public void applyElimination(Player player) {
    participants
        .find(player.getUniqueId())
        .ifPresent(this::removeTeamEntry);
    applyEliminatedPlayerState(player);
  }

  public void applyEliminatedPlayerState(Player player) {
    player.closeInventory();
    player.setFireTicks(0);
    player.setFallDistance(0.0F);
    player.setVelocity(new Vector());
    player.setGameMode(GameMode.SPECTATOR);
    if (gameScoreboard != null) {
      player.setScoreboard(gameScoreboard);
    }
  }

  public String rosterSummary() {
    if (!prepared) {
      return "teams=0, participants=0";
    }
    String sizes =
        scoreboardTeams.entrySet().stream()
            .map(entry -> entry.getKey() + "=" + entry.getValue().getSize())
            .collect(Collectors.joining(", "));
    return "teams=" + scoreboardTeams.size() + ", participants=" + participants.size()
        + ", sizes={" + sizes + "}";
  }

  private Map<Integer, Location> resolveSpawns(World world, double centerX, double centerZ) {
    Map<Integer, HorizontalPoint> targets =
        spawnPointCalculator.calculate(
            settings.teamCount(),
            centerX,
            centerZ,
            settings.spawnRadius(),
            settings.angleOffsetDegrees());
    Map<Integer, Location> resolved = new LinkedHashMap<>();
    for (Map.Entry<Integer, HorizontalPoint> entry : targets.entrySet()) {
      Location location =
          safeSpawnFinder
              .find(
                  world,
                  entry.getValue(),
                  settings.safeSearchRadius(),
                  settings.verticalClearance())
              .orElseThrow(
                  () ->
                      new IllegalStateException(
                          "No safe spawn found for team "
                              + entry.getKey()
                              + " within "
                              + settings.safeSearchRadius()
                              + " blocks"));
      resolved.put(entry.getKey(), location);
    }
    return resolved;
  }

  private void createScoreboard() {
    ScoreboardManager manager = Bukkit.getScoreboardManager();
    if (manager == null) {
      throw new IllegalStateException("Bukkit scoreboard manager is unavailable");
    }
    gameScoreboard = manager.getNewScoreboard();
    for (int teamId = 1; teamId <= settings.teamCount(); teamId++) {
      Team team = gameScoreboard.registerNewTeam("lf_team_" + teamId);
      ChatColor color = TEAM_COLORS.get(teamId - 1);
      team.setDisplayName(teamId + "팀");
      team.setColor(color);
      team.setPrefix(color + "[" + teamId + "팀] " + ChatColor.RESET);
      team.setAllowFriendlyFire(settings.friendlyFire());
      team.setCanSeeFriendlyInvisibles(true);
      team.setOption(Team.Option.NAME_TAG_VISIBILITY, Team.OptionStatus.FOR_OWN_TEAM);
      scoreboardTeams.put(teamId, team);
    }
  }

  private void preparePlayer(Player player, int teamId) {
    Participant participant = participants.registerInitial(player.getUniqueId(), player.getName(), teamId);
    Team team = scoreboardTeams.get(teamId);
    team.addEntry(player.getName());
    player.setScoreboard(gameScoreboard);
    player.giveExpLevels(settings.startingExperienceLevels());
    if (!player.teleport(teamSpawns.get(teamId))) {
      throw new IllegalStateException("Teleport failed for player " + player.getName());
    }
    player.sendMessage(
        team.getColor() + "당신은 " + teamId + "팀입니다. 시작 위치로 이동했습니다.");
    participant.setConnected(true);
  }

  private void reconnectParticipant(Player player, Participant participant) {
    player.setScoreboard(gameScoreboard);
    if (participant.getTeamId() != null
        && (participant.getState() == ParticipantState.ALIVE
            || participant.getState() == ParticipantState.DOWNED)) {
      scoreboardTeams.get(participant.getTeamId()).addEntry(player.getName());
    }
    if (participant.getState() == ParticipantState.SPECTATING
        || participant.getState() == ParticipantState.ELIMINATED) {
      applyEliminatedPlayerState(player);
    }
    player.sendMessage(ChatColor.AQUA + "기존 참가자 상태와 팀이 복구되었습니다.");
  }

  private void registerLateSpectator(Player player) {
    snapshots.put(player.getUniqueId(), PlayerSnapshot.capture(player));
    participants.registerSpectator(player.getUniqueId(), player.getName());
    player.setScoreboard(gameScoreboard);
    player.setGameMode(GameMode.SPECTATOR);
    player.sendMessage(ChatColor.YELLOW + "진행 중인 게임에는 관전자로 참가합니다.");
  }

  private void removeTeamEntry(Participant participant) {
    Integer teamId = participant.getTeamId();
    if (teamId == null) {
      return;
    }
    Team team = scoreboardTeams.get(teamId);
    if (team != null) {
      team.removeEntry(participant.getPlayerName());
    }
  }

  private void applyPendingRestore(Player player) {
    PlayerSnapshot snapshot = pendingRestores.remove(player.getUniqueId());
    if (snapshot != null) {
      snapshot.restore(player);
      player.sendMessage(ChatColor.GREEN + "이전 게임 시작 전 상태가 복구되었습니다.");
    }
  }

  private String spawnSummary() {
    return teamSpawns.entrySet().stream()
        .map(
            entry ->
                entry.getKey()
                    + "=("
                    + entry.getValue().getBlockX()
                    + ","
                    + entry.getValue().getBlockY()
                    + ","
                    + entry.getValue().getBlockZ()
                    + ")")
        .collect(Collectors.joining(", ", "spawns={", "}"));
  }

  private RuntimeException appendFailure(RuntimeException previous, RuntimeException next) {
    if (previous == null) {
      return next;
    }
    previous.addSuppressed(next);
    return previous;
  }
}
