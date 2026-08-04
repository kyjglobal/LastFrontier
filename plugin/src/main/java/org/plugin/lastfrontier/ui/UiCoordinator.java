package org.plugin.lastfrontier.ui;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.logging.Level;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.boss.BossBar;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.scoreboard.DisplaySlot;
import org.bukkit.scoreboard.Criteria;
import org.bukkit.scoreboard.Objective;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;
import org.plugin.lastfrontier.border.BorderCoordinator;
import org.plugin.lastfrontier.border.BorderUiState;
import org.plugin.lastfrontier.game.GameTaskRegistry;
import org.plugin.lastfrontier.match.MatchCoordinator;
import org.plugin.lastfrontier.match.MatchOutcome;
import org.plugin.lastfrontier.match.MatchOutcomeType;
import org.plugin.lastfrontier.participant.Participant;
import org.plugin.lastfrontier.participant.ParticipantRegistry;
import org.plugin.lastfrontier.participant.ParticipantState;
import org.plugin.lastfrontier.team.TeamCoordinator;
import net.md_5.bungee.api.ChatMessageType;
import net.md_5.bungee.api.chat.TextComponent;

/** Owns every temporary visual created for one running game. */
public final class UiCoordinator {

  private static final int SIDEBAR_LINE_COUNT = 6;

  private final JavaPlugin plugin;
  private final BorderCoordinator borderCoordinator;
  private final ParticipantRegistry participants;
  private final TeamCoordinator teamCoordinator;
  private final MatchCoordinator matchCoordinator;
  private final GameTaskRegistry taskRegistry;
  private final UiSettings settings;
  private final GameUiComposer composer = new GameUiComposer();
  private final List<Team> sidebarTeams = new ArrayList<>();
  private Scoreboard scoreboard;
  private Objective sidebarObjective;
  private BossBar bossBar;
  private UiTicker ticker;
  private MatchOutcome displayedResult;
  private boolean prepared;

  public UiCoordinator(
      JavaPlugin plugin,
      BorderCoordinator borderCoordinator,
      ParticipantRegistry participants,
      TeamCoordinator teamCoordinator,
      MatchCoordinator matchCoordinator,
      GameTaskRegistry taskRegistry,
      UiSettings settings) {
    this.plugin = Objects.requireNonNull(plugin, "plugin");
    this.borderCoordinator = Objects.requireNonNull(borderCoordinator, "borderCoordinator");
    this.participants = Objects.requireNonNull(participants, "participants");
    this.teamCoordinator = Objects.requireNonNull(teamCoordinator, "teamCoordinator");
    this.matchCoordinator = Objects.requireNonNull(matchCoordinator, "matchCoordinator");
    this.taskRegistry = Objects.requireNonNull(taskRegistry, "taskRegistry");
    this.settings = Objects.requireNonNull(settings, "settings");
  }

  public void prepareGame() {
    if (prepared) {
      plugin.getLogger().warning("Ignored duplicate UI preparation without stopping the game.");
      return;
    }
    prepared = true;
    try {
      scoreboard = teamCoordinator.getGameScoreboard();
      if (settings.scoreboardEnabled()) {
        try {
          createSidebar();
        } catch (RuntimeException exception) {
          plugin.getLogger().log(
              Level.WARNING, "Sidebar creation failed; the game will continue without it.", exception);
          cleanupSidebar();
        }
      }
      if (settings.bossBarEnabled()) {
        try {
          bossBar =
              Bukkit.createBossBar(
                  ChatColor.BLUE + "자기장 준비 중", BarColor.BLUE, BarStyle.SOLID);
        } catch (RuntimeException exception) {
          plugin.getLogger().log(
              Level.WARNING, "Boss bar creation failed; the game will continue without it.", exception);
        }
      }
    } catch (RuntimeException exception) {
      scoreboard = null;
      plugin.getLogger().log(
          Level.WARNING, "Game UI preparation failed without stopping the game.", exception);
    }
  }

  public void startGame() {
    if (!prepared) {
      plugin.getLogger().warning("Game UI was not prepared; the game will continue without it.");
      return;
    }
    displayedResult = null;
    refreshSafely();
    if (!settings.anyEnabled()) {
      return;
    }
    UiTicker newTicker = new UiTicker();
    ticker = newTicker;
    taskRegistry.register(newTicker);
    try {
      newTicker.schedule();
    } catch (RuntimeException exception) {
      newTicker.cancel();
      plugin.getLogger().log(
          Level.WARNING, "Game UI ticker failed to start; the game will continue.", exception);
    }
  }

  public void showResult(MatchOutcome outcome) {
    displayedResult = Objects.requireNonNull(outcome, "outcome");
    refreshSafely();
    if (!settings.actionBarEnabled()) {
      return;
    }
    String title =
        outcome.type() == MatchOutcomeType.VICTORY
            ? ChatColor.GOLD.toString() + outcome.winningTeamId() + "팀 승리!"
            : ChatColor.YELLOW + "무승부";
    String subtitle =
        ChatColor.GRAY.toString()
            + matchCoordinator.getEndDelaySeconds()
            + "초 후 게임을 종료합니다";
    for (Participant participant : participants.all()) {
      Player player = Bukkit.getPlayer(participant.getUniqueId());
      if (player != null && player.isOnline()) {
        try {
          player.sendTitle(title, subtitle, 10, 60, 10);
        } catch (RuntimeException exception) {
          logPlayerFailure(player, "result title", exception);
        }
      }
    }
  }

  public void handleJoin(Player player, boolean gameActive) {
    if (!gameActive || !prepared || participants.find(player.getUniqueId()).isEmpty()) {
      return;
    }
    try {
      if (bossBar != null) {
        bossBar.addPlayer(player);
      }
      refreshPlayerSafely(player);
    } catch (RuntimeException exception) {
      logPlayerFailure(player, "join UI", exception);
    }
  }

  public void handleQuit(Player player) {
    try {
      if (bossBar != null) {
        bossBar.removePlayer(player);
      }
    } catch (RuntimeException exception) {
      logPlayerFailure(player, "quit UI", exception);
    }
  }

  public void resetGame() {
    RuntimeException failure = null;
    if (ticker != null) {
      try {
        ticker.cancel();
      } catch (RuntimeException exception) {
        failure = exception;
      }
    }

    for (Participant participant : participants.all()) {
      Player player = Bukkit.getPlayer(participant.getUniqueId());
      if (player == null || !player.isOnline()) {
        continue;
      }
      try {
        clearPlayerUi(player);
      } catch (RuntimeException exception) {
        failure = appendFailure(failure, exception);
      }
    }
    if (bossBar != null) {
      try {
        bossBar.removeAll();
      } catch (RuntimeException exception) {
        failure = appendFailure(failure, exception);
      }
    }
    if (sidebarObjective != null) {
      try {
        sidebarObjective.unregister();
      } catch (IllegalStateException ignored) {
        // A partial or repeated cleanup may already have removed it.
      } catch (RuntimeException exception) {
        failure = appendFailure(failure, exception);
      }
    }
    for (Team team : new ArrayList<>(sidebarTeams)) {
      try {
        team.unregister();
      } catch (IllegalStateException ignored) {
        // A partial or repeated cleanup may already have removed it.
      } catch (RuntimeException exception) {
        failure = appendFailure(failure, exception);
      }
    }

    ticker = null;
    bossBar = null;
    sidebarObjective = null;
    sidebarTeams.clear();
    scoreboard = null;
    displayedResult = null;
    prepared = false;
    if (failure != null) {
      throw failure;
    }
  }

  public String statusSummary() {
    return "ui="
        + (prepared ? "active" : "inactive")
        + ", refresh="
        + settings.updateTicks()
        + "t, viewers="
        + (bossBar == null ? 0 : bossBar.getPlayers().size());
  }

  private void createSidebar() {
    sidebarObjective =
        scoreboard.registerNewObjective(
            "lf_ui", Criteria.DUMMY, ChatColor.GOLD + "LastFrontier");
    sidebarObjective.setDisplaySlot(DisplaySlot.SIDEBAR);
    ChatColor[] colors = ChatColor.values();
    for (int index = 0; index < SIDEBAR_LINE_COUNT; index++) {
      Team lineTeam = scoreboard.registerNewTeam("lf_ui_line_" + index);
      String entry = colors[index].toString() + ChatColor.RESET;
      lineTeam.addEntry(entry);
      sidebarObjective.getScore(entry).setScore(SIDEBAR_LINE_COUNT - index);
      sidebarTeams.add(lineTeam);
    }
  }

  private void cleanupSidebar() {
    if (sidebarObjective != null) {
      try {
        sidebarObjective.unregister();
      } catch (RuntimeException ignored) {
        // Best-effort cleanup after partial UI construction.
      }
      sidebarObjective = null;
    }
    for (Team team : new ArrayList<>(sidebarTeams)) {
      try {
        team.unregister();
      } catch (RuntimeException ignored) {
        // Best-effort cleanup after partial UI construction.
      }
    }
    sidebarTeams.clear();
  }

  private void refreshSafely() {
    try {
      refresh();
    } catch (RuntimeException exception) {
      plugin.getLogger().log(Level.WARNING, "Game UI refresh failed without stopping the game.", exception);
    }
  }

  private void refresh() {
    if (!prepared) {
      return;
    }
    BorderUiState border = borderCoordinator.uiState().orElse(null);
    if (border == null) {
      return;
    }
    ParticipantCounts counts = participantCounts();
    MatchOutcome outcome = displayedResult == null ? matchCoordinator.getOutcome() : displayedResult;
    UiFrame commonFrame =
        composer.compose(
            ParticipantState.ALIVE,
            counts.alivePlayers(),
            counts.aliveTeams(),
            border,
            outcome,
            matchCoordinator.getEndDelaySeconds(),
            false);
    updateBossBar(commonFrame);
    updateSidebar(commonFrame.sidebarLines());

    for (Participant participant : participants.all()) {
      Player player = Bukkit.getPlayer(participant.getUniqueId());
      if (player != null && player.isOnline()) {
        refreshPlayerSafely(player, participant, counts, border, outcome);
      }
    }
  }

  private void refreshPlayerSafely(Player player) {
    BorderUiState border = borderCoordinator.uiState().orElse(null);
    Participant participant = participants.find(player.getUniqueId()).orElse(null);
    if (border == null || participant == null) {
      return;
    }
    ParticipantCounts counts = participantCounts();
    MatchOutcome outcome = displayedResult == null ? matchCoordinator.getOutcome() : displayedResult;
    refreshPlayerSafely(player, participant, counts, border, outcome);
  }

  private void refreshPlayerSafely(
      Player player,
      Participant participant,
      ParticipantCounts counts,
      BorderUiState border,
      MatchOutcome outcome) {
    try {
      if (bossBar != null) {
        bossBar.addPlayer(player);
      }
      if (!settings.actionBarEnabled()) {
        return;
      }
      boolean outsideNextBorder =
          settings.nextBorderWarningEnabled()
              && border
                  .nextZone()
                  .map(zone -> !zone.contains(player.getLocation().getX(), player.getLocation().getZ()))
                  .orElse(false);
      UiFrame frame =
          composer.compose(
              participant.getState(),
              counts.alivePlayers(),
              counts.aliveTeams(),
              border,
              outcome,
              matchCoordinator.getEndDelaySeconds(),
              outsideNextBorder);
      ChatColor color =
          outcome.isTerminal()
              ? ChatColor.GOLD
              : participant.getState() == ParticipantState.ELIMINATED
                      || participant.getState() == ParticipantState.SPECTATING
                  ? ChatColor.GRAY
                  : outsideNextBorder ? ChatColor.RED : ChatColor.AQUA;
      player
          .spigot()
          .sendMessage(
              ChatMessageType.ACTION_BAR,
              TextComponent.fromLegacyText(color + frame.actionBar()));
    } catch (RuntimeException exception) {
      logPlayerFailure(player, "action bar", exception);
    }
  }

  private void updateBossBar(UiFrame frame) {
    if (bossBar == null) {
      return;
    }
    bossBar.setTitle(frame.bossTitle());
    bossBar.setProgress(frame.bossProgress());
    bossBar.setColor(
        switch (frame.bossTone()) {
          case WAITING -> BarColor.BLUE;
          case SHRINKING -> BarColor.RED;
          case COMPLETE -> BarColor.PURPLE;
          case RESULT -> BarColor.YELLOW;
        });
  }

  private void updateSidebar(List<String> lines) {
    if (sidebarObjective == null) {
      return;
    }
    for (int index = 0; index < sidebarTeams.size(); index++) {
      String text = index < lines.size() ? ChatColor.WHITE + lines.get(index) : "";
      sidebarTeams.get(index).setPrefix(text);
    }
  }

  private ParticipantCounts participantCounts() {
    int alivePlayers = 0;
    Set<Integer> aliveTeams = new HashSet<>();
    for (Participant participant : participants.all()) {
      if (participant.getTeamId() != null
          && (participant.getState() == ParticipantState.ALIVE
              || participant.getState() == ParticipantState.DOWNED)) {
        alivePlayers++;
        aliveTeams.add(participant.getTeamId());
      }
    }
    return new ParticipantCounts(alivePlayers, aliveTeams.size());
  }

  private void clearPlayerUi(Player player) {
    player
        .spigot()
        .sendMessage(ChatMessageType.ACTION_BAR, new TextComponent(""));
    player.resetTitle();
  }

  private void logPlayerFailure(Player player, String layer, RuntimeException exception) {
    plugin
        .getLogger()
        .log(
            Level.WARNING,
            "Failed to update " + layer + " for " + player.getName() + ".",
            exception);
  }

  private RuntimeException appendFailure(RuntimeException previous, RuntimeException next) {
    if (previous == null) {
      return next;
    }
    previous.addSuppressed(next);
    return previous;
  }

  private record ParticipantCounts(int alivePlayers, int aliveTeams) {}

  private final class UiTicker implements Runnable, GameTaskRegistry.CancellableTask {

    private BukkitTask task;
    private boolean cancelled;

    void schedule() {
      task =
          Bukkit.getScheduler()
              .runTaskTimer(plugin, this, settings.updateTicks(), settings.updateTicks());
    }

    @Override
    public void run() {
      refreshSafely();
    }

    @Override
    public void cancel() {
      if (cancelled) {
        return;
      }
      cancelled = true;
      if (task != null) {
        task.cancel();
      }
      taskRegistry.unregister(this);
      if (ticker == this) {
        ticker = null;
      }
    }
  }
}
