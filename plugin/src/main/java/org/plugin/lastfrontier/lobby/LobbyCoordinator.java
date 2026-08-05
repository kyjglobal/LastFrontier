package org.plugin.lastfrontier.lobby;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.Random;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.boss.BossBar;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;
import org.plugin.lastfrontier.game.GameManager;
import org.plugin.lastfrontier.game.GameState;
import org.plugin.lastfrontier.management.GameStartCheck;
import org.plugin.lastfrontier.management.GameStartValidator;
import org.plugin.lastfrontier.team.TeamSettings;

/** Coordinates the command-free lobby roster, readiness countdown and locked match plan. */
public final class LobbyCoordinator {

  private final JavaPlugin plugin;
  private final GameManager gameManager;
  private final GameStartValidator gameStartValidator;
  private final LobbySessionService session;
  private final Random random;
  private final int countdownSeconds;
  private BukkitTask countdownTask;
  private BossBar countdownBossBar;
  private int countdownRemaining;
  private boolean countdownRequiresReady = true;
  private MatchPlan activePlan;
  private Runnable viewRefresher = () -> {};

  public LobbyCoordinator(
      JavaPlugin plugin,
      GameManager gameManager,
      GameStartValidator gameStartValidator,
      TeamSettings teamSettings,
      Random random) {
    this.plugin = Objects.requireNonNull(plugin, "plugin");
    this.gameManager = Objects.requireNonNull(gameManager, "gameManager");
    this.gameStartValidator = Objects.requireNonNull(gameStartValidator, "gameStartValidator");
    this.session = new LobbySessionService(teamSettings.teamCount());
    this.random = Objects.requireNonNull(random, "random");
    this.countdownSeconds =
        Math.max(3, Math.min(60, plugin.getConfig().getInt("lobby.countdown-seconds", 5)));
  }

  public void bindViewRefresher(Runnable viewRefresher) {
    this.viewRefresher = Objects.requireNonNull(viewRefresher, "viewRefresher");
  }

  public String join(Player player) {
    if (gameManager.getState() != GameState.IDLE) {
      return "이미 경기가 진행 중입니다.";
    }
    boolean changed = session.join(player.getUniqueId(), player.getName());
    afterLobbyChange();
    return changed ? null : "이미 경기 대기 명단에 참가하고 있습니다.";
  }

  public String leave(Player player) {
    if (gameManager.getState() != GameState.IDLE) {
      return "진행 중인 경기에서는 참가를 취소할 수 없습니다.";
    }
    boolean changed = session.leave(player.getUniqueId());
    afterLobbyChange();
    return changed ? null : "현재 경기 대기 명단에 참가하고 있지 않습니다.";
  }

  public String selectTeam(Player player, int teamId) {
    if (gameManager.getState() != GameState.IDLE) {
      return "경기 진행 중에는 팀을 변경할 수 없습니다.";
    }
    String result = session.selectTeam(player.getUniqueId(), teamId);
    afterLobbyChange();
    return result;
  }

  public String toggleReady(Player player) {
    if (gameManager.getState() != GameState.IDLE) {
      return "경기 진행 중에는 준비 상태를 변경할 수 없습니다.";
    }
    String result = session.toggleReady(player.getUniqueId());
    afterLobbyChange();
    return result;
  }

  public String changeTeamCount(int delta) {
    if (gameManager.getState() != GameState.IDLE) {
      return "경기 진행 중에는 팀 수를 변경할 수 없습니다.";
    }
    int requested = session.teamCount() + delta;
    if (!session.setTeamCount(requested)) {
      return "팀 수는 1~16개 사이에서 설정할 수 있습니다.";
    }
    afterLobbyChange();
    return null;
  }

  public String toggleAssignmentMode() {
    if (gameManager.getState() != GameState.IDLE) {
      return "경기 진행 중에는 배정 방식을 변경할 수 없습니다.";
    }
    TeamAssignmentMode next =
        session.assignmentMode() == TeamAssignmentMode.DIRECT
            ? TeamAssignmentMode.RANDOM
            : TeamAssignmentMode.DIRECT;
    session.setAssignmentMode(next);
    afterLobbyChange();
    return null;
  }

  /** Administrator fallback that keeps the old one-command test workflow available. */
  public String forceStartOnlinePlayers() {
    if (gameManager.getState() != GameState.IDLE) {
      return "이미 경기가 진행 중입니다.";
    }
    if (session.participantCount() == 0) {
      for (Player player : Bukkit.getOnlinePlayers()) {
        session.join(player.getUniqueId(), player.getName());
      }
    }
    if (session.participantCount() > 0 && session.teamCount() > session.participantCount()) {
      session.setTeamCount(session.participantCount());
    }
    session.setAssignmentMode(TeamAssignmentMode.RANDOM);
    afterLobbyChange();
    return requestCountdown(false);
  }

  public String forceStartSelectedPlayers() {
    return requestCountdown(false);
  }

  public MatchPlan requireActivePlan() {
    if (activePlan == null) {
      throw new IllegalStateException("No locked lobby match plan is available");
    }
    return activePlan;
  }

  public Collection<Player> activePlayers() {
    MatchPlan plan = requireActivePlan();
    List<Player> players = new ArrayList<>();
    for (MatchEntrant entrant : plan.entrants()) {
      Player player = Bukkit.getPlayer(entrant.uniqueId());
      if (player == null || !player.isOnline()) {
        throw new IllegalStateException("Selected participant left before preparation: " + entrant.playerName());
      }
      players.add(player);
    }
    return players;
  }

  public void finishGame() {
    cancelCountdown(null);
    activePlan = null;
    session.resetReady();
    for (LobbyParticipantView participant : List.copyOf(session.participants())) {
      Player player = Bukkit.getPlayer(participant.uniqueId());
      if (player == null || !player.isOnline()) {
        session.leave(participant.uniqueId());
      }
    }
    viewRefresher.run();
  }

  public void handleQuit(Player player) {
    if (gameManager.getState() == GameState.IDLE) {
      session.leave(player.getUniqueId());
      afterLobbyChange();
    }
  }

  public void shutdown() {
    cancelCountdown(null);
    activePlan = null;
  }

  public List<LobbyParticipantView> participants() {
    return session.participants();
  }

  public LobbyParticipantView participant(UUID uniqueId) {
    return session.participant(uniqueId);
  }

  public int participantCount() {
    return session.participantCount();
  }

  public int readyCount() {
    return session.readyCount();
  }

  public int teamCount() {
    return session.teamCount();
  }

  public int teamSize(int teamId) {
    return session.teamSize(teamId);
  }

  public int teamCapacity(int teamId) {
    return session.teamCapacity(teamId);
  }

  public TeamAssignmentMode assignmentMode() {
    return session.assignmentMode();
  }

  public boolean isCountingDown() {
    return countdownTask != null;
  }

  public boolean isMatchIdle() {
    return gameManager.getState() == GameState.IDLE;
  }

  public int countdownRemaining() {
    return countdownRemaining;
  }

  public int countdownDurationSeconds() {
    return countdownSeconds;
  }

  public String statusSummary() {
    return "lobby="
        + (isCountingDown() ? "countdown:" + countdownRemaining : "waiting")
        + ", players="
        + participantCount()
        + ", ready="
        + readyCount()
        + ", teams="
        + teamCount()
        + ", assignment="
        + assignmentMode();
  }

  private void afterLobbyChange() {
    if (countdownTask != null && !countdownRequiresReady) {
      cancelCountdown("경기 구성이 변경되어 카운트다운이 취소되었습니다.");
    }
    reevaluateCountdown();
    viewRefresher.run();
  }

  private void reevaluateCountdown() {
    boolean requireReady = countdownTask == null || countdownRequiresReady;
    LobbyStartCheck check = validateStart(requireReady);
    if (!check.allowed()) {
      if (countdownTask != null) {
        cancelCountdown("경기 시작 조건이 변경되어 카운트다운이 취소되었습니다.");
      }
      return;
    }
    if (countdownTask == null) {
      beginCountdown(true);
    }
  }

  private String requestCountdown(boolean requireReady) {
    LobbyStartCheck check = validateStart(requireReady);
    if (!check.allowed()) {
      return "게임을 시작할 수 없습니다: " + check.reason();
    }
    cancelCountdown(null);
    beginCountdown(requireReady);
    return null;
  }

  private void beginCountdown(boolean requireReady) {
    countdownRequiresReady = requireReady;
    countdownRemaining = countdownSeconds;
    countdownBossBar =
        Bukkit.createBossBar("경기 시작 준비 중", BarColor.GREEN, BarStyle.SOLID);
    for (LobbyParticipantView participant : session.participants()) {
      Player player = Bukkit.getPlayer(participant.uniqueId());
      if (player != null && player.isOnline()) {
        countdownBossBar.addPlayer(player);
      }
    }
    broadcastToParticipants(
        ChatColor.GREEN
            + (requireReady
                ? "모든 참가자가 준비했습니다. 경기 시작 카운트다운을 시작합니다."
                : "경기 시작 요청을 확인했습니다. 카운트다운을 시작합니다."));
    countdownTask =
        Bukkit.getScheduler()
            .runTaskTimer(
                plugin,
                () -> {
                  LobbyStartCheck check = validateStart(countdownRequiresReady);
                  if (!check.allowed()) {
                    cancelCountdown("경기 시작 조건이 변경되어 카운트다운이 취소되었습니다.");
                    viewRefresher.run();
                    return;
                  }
                  if (countdownRemaining <= 0) {
                    boolean readyRequired = countdownRequiresReady;
                    String failure = startLockedPlan(readyRequired);
                    if (failure != null) {
                      broadcastToParticipants(ChatColor.RED + failure);
                    }
                    viewRefresher.run();
                    return;
                  }
                  countdownBossBar.setTitle("경기 시작까지 " + countdownRemaining + "초");
                  countdownBossBar.setProgress(
                      Math.max(0.0, Math.min(1.0, countdownRemaining / (double) countdownSeconds)));
                  if (countdownRemaining <= 5 || countdownRemaining % 5 == 0) {
                    for (LobbyParticipantView participant : session.participants()) {
                      Player player = Bukkit.getPlayer(participant.uniqueId());
                      if (player != null && player.isOnline()) {
                        player.sendTitle(
                            ChatColor.GOLD + Integer.toString(countdownRemaining),
                            ChatColor.YELLOW + "경기 시작까지",
                            0,
                            25,
                            5);
                      }
                    }
                  }
                  countdownRemaining--;
                  viewRefresher.run();
                },
                0L,
                20L);
  }

  private String startLockedPlan(boolean requireReady) {
    LobbyStartCheck check = validateStart(requireReady);
    if (!check.allowed()) {
      cancelCountdown(null);
      return "게임을 시작할 수 없습니다: " + check.reason();
    }
    MatchPlan plan = session.buildPlan(random);
    for (MatchEntrant entrant : plan.entrants()) {
      Player player = Bukkit.getPlayer(entrant.uniqueId());
      if (player == null || !player.isOnline()) {
        cancelCountdown(null);
        return entrant.playerName() + " 님이 오프라인 상태입니다.";
      }
    }
    cancelCountdown(null);
    activePlan = plan;
    try {
      if (!gameManager.startGame()) {
        activePlan = null;
        return "게임 상태가 변경되어 시작하지 못했습니다.";
      }
      session.resetReady();
      viewRefresher.run();
      return null;
    } catch (RuntimeException exception) {
      activePlan = null;
      throw exception;
    }
  }

  private LobbyStartCheck validateStart(boolean requireReady) {
    if (gameManager.getState() != GameState.IDLE) {
      return LobbyStartCheck.deny("이미 경기가 진행 중입니다.");
    }
    GameStartCheck serverCheck =
        gameStartValidator.validate(
            session.participantCount(), Bukkit.getWorld(gameStartValidator.worldName()) != null);
    if (!serverCheck.allowed()) {
      return LobbyStartCheck.deny(serverCheck.reason());
    }
    return session.validate(requireReady);
  }

  private void cancelCountdown(String message) {
    BukkitTask task = countdownTask;
    countdownTask = null;
    if (task != null) {
      task.cancel();
    }
    if (countdownBossBar != null) {
      countdownBossBar.removeAll();
      countdownBossBar = null;
    }
    countdownRemaining = 0;
    countdownRequiresReady = true;
    if (message != null) {
      broadcastToParticipants(ChatColor.YELLOW + message);
    }
  }

  private void broadcastToParticipants(String message) {
    for (LobbyParticipantView participant : session.participants()) {
      Player player = Bukkit.getPlayer(participant.uniqueId());
      if (player != null && player.isOnline()) {
        player.sendMessage(message);
      }
    }
  }
}
