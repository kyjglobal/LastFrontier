package org.plugin.lastfrontier.ui;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Level;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.scoreboard.DisplaySlot;
import org.bukkit.scoreboard.Criteria;
import org.bukkit.scoreboard.Objective;
import org.bukkit.scoreboard.Scoreboard;
import org.bukkit.scoreboard.Team;
import org.plugin.lastfrontier.border.BorderCoordinator;
import org.plugin.lastfrontier.border.BorderPhase;
import org.plugin.lastfrontier.border.BorderUiState;
import org.plugin.lastfrontier.game.GameTaskRegistry;
import org.plugin.lastfrontier.match.MatchCoordinator;
import org.plugin.lastfrontier.match.MatchOutcome;
import org.plugin.lastfrontier.match.MatchOutcomeType;
import org.plugin.lastfrontier.match.MatchTimeCoordinator;
import org.plugin.lastfrontier.message.GameFlowMessages;
import org.plugin.lastfrontier.participant.Participant;
import org.plugin.lastfrontier.participant.ParticipantRegistry;
import org.plugin.lastfrontier.participant.ParticipantState;
import org.plugin.lastfrontier.team.TeamCoordinator;
import net.md_5.bungee.api.ChatMessageType;
import net.md_5.bungee.api.chat.TextComponent;

/** Owns every temporary visual created for one running game. */
public final class UiCoordinator {

  private static final int SIDEBAR_LINE_COUNT = 6;
  private static final int DANGER_TITLE_FADE_IN_TICKS = 0;
  private static final int DANGER_TITLE_STAY_TICKS = 20;
  private static final int DANGER_TITLE_FADE_OUT_TICKS = 5;
  private static final int FLOW_TITLE_FADE_IN_TICKS = 10;
  private static final int START_TITLE_STAY_TICKS = 60;
  private static final int RESULT_TITLE_STAY_TICKS = 180;
  private static final int FLOW_TITLE_FADE_OUT_TICKS = 10;

  private final JavaPlugin plugin;
  private final BorderCoordinator borderCoordinator;
  private final ParticipantRegistry participants;
  private final TeamCoordinator teamCoordinator;
  private final MatchCoordinator matchCoordinator;
  private final MatchTimeCoordinator matchTimeCoordinator;
  private final GameTaskRegistry taskRegistry;
  private final UiSettings settings;
  private final GameUiComposer composer = new GameUiComposer();
  private final List<Team> sidebarTeams = new ArrayList<>();
  private final Set<UUID> dangerTitleViewers = new HashSet<>();
  private Scoreboard scoreboard;
  private Objective sidebarObjective;
  private UiTicker ticker;
  private MatchOutcome displayedResult;
  private long uiElapsedTicks;
  private boolean prepared;
  private ActionBarOverrideProvider actionBarOverrideProvider = ActionBarOverrideProvider.NONE;
  private boolean actionBarOverrideProviderBound;

  public UiCoordinator(
      JavaPlugin plugin,
      BorderCoordinator borderCoordinator,
      ParticipantRegistry participants,
      TeamCoordinator teamCoordinator,
      MatchCoordinator matchCoordinator,
      MatchTimeCoordinator matchTimeCoordinator,
      GameTaskRegistry taskRegistry,
      UiSettings settings) {
    this.plugin = Objects.requireNonNull(plugin, "plugin");
    this.borderCoordinator = Objects.requireNonNull(borderCoordinator, "borderCoordinator");
    this.participants = Objects.requireNonNull(participants, "participants");
    this.teamCoordinator = Objects.requireNonNull(teamCoordinator, "teamCoordinator");
    this.matchCoordinator = Objects.requireNonNull(matchCoordinator, "matchCoordinator");
    this.matchTimeCoordinator =
        Objects.requireNonNull(matchTimeCoordinator, "matchTimeCoordinator");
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
    } catch (RuntimeException exception) {
      scoreboard = null;
      plugin.getLogger().log(
          Level.WARNING, "Game UI preparation failed without stopping the game.", exception);
    }
  }

  public void bindActionBarOverrideProvider(ActionBarOverrideProvider provider) {
    if (actionBarOverrideProviderBound) {
      throw new IllegalStateException("Action bar override provider is already bound");
    }
    actionBarOverrideProvider = Objects.requireNonNull(provider, "provider");
    actionBarOverrideProviderBound = true;
  }

  public void startGame() {
    if (!prepared) {
      plugin.getLogger().warning("Game UI was not prepared; the game will continue without it.");
      return;
    }
    displayedResult = null;
    uiElapsedTicks = 0L;
    refreshSafely();
    showStartTitle();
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
    String title =
        (outcome.type() == MatchOutcomeType.VICTORY ? ChatColor.GOLD : ChatColor.YELLOW)
            + GameFlowMessages.resultTitle(outcome);
    String subtitle = ChatColor.GRAY + GameFlowMessages.resultSubtitle();
    for (Participant participant : participants.all()) {
      Player player = Bukkit.getPlayer(participant.getUniqueId());
      if (player != null && player.isOnline()) {
        try {
          player.sendTitle(
              title,
              subtitle,
              FLOW_TITLE_FADE_IN_TICKS,
              RESULT_TITLE_STAY_TICKS,
              FLOW_TITLE_FADE_OUT_TICKS);
        } catch (RuntimeException exception) {
          logPlayerFailure(player, "result title", exception);
        }
      }
    }
  }

  private void showStartTitle() {
    String title = ChatColor.RED + GameFlowMessages.startTitle();
    String subtitle = ChatColor.GOLD + GameFlowMessages.startSubtitle();
    for (Participant participant : participants.all()) {
      Player player = Bukkit.getPlayer(participant.getUniqueId());
      if (player != null && player.isOnline()) {
        try {
          player.sendTitle(
              title,
              subtitle,
              FLOW_TITLE_FADE_IN_TICKS,
              START_TITLE_STAY_TICKS,
              FLOW_TITLE_FADE_OUT_TICKS);
        } catch (RuntimeException exception) {
          logPlayerFailure(player, "start title", exception);
        }
      }
    }
  }

  public void handleJoin(Player player, boolean gameActive) {
    if (!gameActive || !prepared || participants.find(player.getUniqueId()).isEmpty()) {
      return;
    }
    try {
      refreshPlayerSafely(player);
    } catch (RuntimeException exception) {
      logPlayerFailure(player, "join UI", exception);
    }
  }

  public void handleQuit(Player player) {
    dangerTitleViewers.remove(player.getUniqueId());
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
    sidebarObjective = null;
    sidebarTeams.clear();
    scoreboard = null;
    displayedResult = null;
    uiElapsedTicks = 0L;
    dangerTitleViewers.clear();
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
        + "t, actionbar="
        + settings.actionBarEnabled()
        + ", sidebar="
        + settings.scoreboardEnabled()
        + ", danger-warning="
        + settings.borderDangerWarningIntervalTicks()
        + 't';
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
            false,
            false,
            false,
            matchTimeCoordinator.uiState());
    updateSidebar(commonFrame.sidebarLines());

    for (Participant participant : participants.all()) {
      Player player = Bukkit.getPlayer(participant.getUniqueId());
      if (player != null && player.isOnline()) {
        refreshPlayerSafely(player, participant, counts, border, outcome);
      }
    }
    uiElapsedTicks += settings.updateTicks();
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
      if (!settings.actionBarEnabled()) {
        return;
      }
      boolean outsideNextBorder =
          settings.nextBorderWarningEnabled()
              && border.phase() == BorderPhase.WAITING
              && border
                  .nextZone()
                  .map(zone -> !zone.contains(player.getLocation().getX(), player.getLocation().getZ()))
                  .orElse(false);
      boolean outsideCurrentBorder =
          !border
              .currentZone()
              .contains(player.getLocation().getX(), player.getLocation().getZ());
      boolean showCurrentBorderWarning =
          outsideCurrentBorder && shouldShowCurrentBorderWarning();
      UiFrame frame =
          composer.compose(
              participant.getState(),
              counts.alivePlayers(),
              counts.aliveTeams(),
              border,
              outcome,
              matchCoordinator.getEndDelaySeconds(),
              outsideNextBorder,
              outsideCurrentBorder,
              showCurrentBorderWarning,
              matchTimeCoordinator.uiState());
      UiMessage actionBar =
          outcome.isTerminal()
              ? frame.actionBar()
              : actionBarOverrideProvider
                  .actionBar(player.getUniqueId())
                  .orElse(frame.actionBar());
      player
          .spigot()
          .sendMessage(
              ChatMessageType.ACTION_BAR,
              TextComponent.fromLegacyText(toLegacyText(actionBar)));
      updateCenterWarning(player, participant.getState(), outcome, outsideCurrentBorder, frame);
    } catch (RuntimeException exception) {
      logPlayerFailure(player, "action bar", exception);
    }
  }

  private void updateCenterWarning(
      Player player,
      ParticipantState participantState,
      MatchOutcome outcome,
      boolean outsideCurrentBorder,
      UiFrame frame) {
    if (frame.centerWarning().isPresent()) {
      player.sendTitle(
          ChatColor.DARK_RED + frame.centerWarning().orElseThrow(),
          "",
          DANGER_TITLE_FADE_IN_TICKS,
          DANGER_TITLE_STAY_TICKS,
          DANGER_TITLE_FADE_OUT_TICKS);
      dangerTitleViewers.add(player.getUniqueId());
      return;
    }
    boolean canReceiveDangerWarning =
        participantState != ParticipantState.ELIMINATED
            && participantState != ParticipantState.SPECTATING
            && !outcome.isTerminal();
    if ((!outsideCurrentBorder || !canReceiveDangerWarning)
        && dangerTitleViewers.remove(player.getUniqueId())) {
      player.resetTitle();
    }
  }

  private String toLegacyText(UiMessage message) {
    StringBuilder result = new StringBuilder();
    for (UiTextSegment segment : message.segments()) {
      result.append(chatColor(segment.tone())).append(segment.text());
    }
    return result.toString();
  }

  private ChatColor chatColor(UiTextTone tone) {
    return switch (tone) {
      case GRAY -> ChatColor.GRAY;
      case WHITE -> ChatColor.WHITE;
      case LIGHT_RED -> ChatColor.RED;
      case DARK_RED -> ChatColor.DARK_RED;
      case GOLD -> ChatColor.GOLD;
    };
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

  private boolean shouldShowCurrentBorderWarning() {
    return uiElapsedTicks % settings.borderDangerWarningIntervalTicks() < settings.updateTicks();
  }

  private void clearPlayerUi(Player player) {
    player
        .spigot()
        .sendMessage(ChatMessageType.ACTION_BAR, new TextComponent(""));
    player.resetTitle();
    dangerTitleViewers.remove(player.getUniqueId());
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
