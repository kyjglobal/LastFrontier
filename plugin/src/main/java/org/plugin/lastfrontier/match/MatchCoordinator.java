package org.plugin.lastfrontier.match;

import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.logging.Level;
import java.util.function.Consumer;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;
import org.plugin.lastfrontier.game.GameManager;
import org.plugin.lastfrontier.game.GameTaskRegistry;
import org.plugin.lastfrontier.message.GameAnnouncementFormatter;
import org.plugin.lastfrontier.message.GameFlowMessages;
import org.plugin.lastfrontier.participant.ParticipantRegistry;
import org.plugin.lastfrontier.participant.ParticipantState;
import org.plugin.lastfrontier.team.TeamCoordinator;

/** Connects pure elimination rules to Bukkit announcements and game shutdown. */
public final class MatchCoordinator {

  private final JavaPlugin plugin;
  private final MatchService service;
  private final TeamCoordinator teamCoordinator;
  private final GameTaskRegistry taskRegistry;
  private final MatchSettings settings;
  private final ParticipantRegistry participants;
  private final MatchTimeoutResolver timeoutResolver = new MatchTimeoutResolver();
  private GameManager gameManager;
  private RegisteredBukkitTask endingTask;
  private Consumer<MatchOutcome> resultListener = ignored -> {};
  private Consumer<UUID> eliminationListener = ignored -> {};
  private boolean resultListenerBound;
  private boolean eliminationListenerBound;

  public MatchCoordinator(
      JavaPlugin plugin,
      ParticipantRegistry participants,
      TeamCoordinator teamCoordinator,
      GameTaskRegistry taskRegistry,
      MatchSettings settings) {
    this.plugin = Objects.requireNonNull(plugin, "plugin");
    this.participants = Objects.requireNonNull(participants, "participants");
    this.service = new MatchService(participants);
    this.teamCoordinator = Objects.requireNonNull(teamCoordinator, "teamCoordinator");
    this.taskRegistry = Objects.requireNonNull(taskRegistry, "taskRegistry");
    this.settings = Objects.requireNonNull(settings, "settings");
  }

  public void bindGameManager(GameManager gameManager) {
    if (this.gameManager != null) {
      throw new IllegalStateException("Game manager is already bound");
    }
    this.gameManager = Objects.requireNonNull(gameManager, "gameManager");
  }

  public void bindResultListener(Consumer<MatchOutcome> resultListener) {
    if (resultListenerBound) {
      throw new IllegalStateException("Result listener is already bound");
    }
    this.resultListener = Objects.requireNonNull(resultListener, "resultListener");
    resultListenerBound = true;
  }

  public void bindEliminationListener(Consumer<UUID> eliminationListener) {
    if (eliminationListenerBound) {
      throw new IllegalStateException("Elimination listener is already bound");
    }
    this.eliminationListener = Objects.requireNonNull(eliminationListener, "eliminationListener");
    eliminationListenerBound = true;
  }

  public void startGame() {
    cancelEndingTask();
    service.start();
  }

  public void resetGame() {
    cancelEndingTask();
    service.reset();
  }

  public boolean canEliminate(UUID uniqueId) {
    return service.canEliminate(uniqueId);
  }

  public EliminationResult eliminate(Player player) {
    EliminationBatchResult batch = eliminateAll(List.of(player.getUniqueId()));
    return new EliminationResult(batch.changed(), batch.outcome());
  }

  public EliminationBatchResult eliminateAll(Collection<UUID> uniqueIds) {
    EliminationBatchResult result = service.eliminateAll(uniqueIds);
    for (UUID uniqueId : result.eliminatedIds()) {
      try {
        eliminationListener.accept(uniqueId);
      } catch (RuntimeException exception) {
        plugin
            .getLogger()
            .log(
                Level.SEVERE,
                "Elimination side effects failed for " + uniqueId + "; match state will continue.",
                exception);
      }
      teamCoordinator.applyElimination(uniqueId);
      String name =
          Bukkit.getOfflinePlayer(uniqueId).getName() == null
              ? uniqueId.toString()
              : Bukkit.getOfflinePlayer(uniqueId).getName();
      Bukkit.broadcastMessage(
          ChatColor.RED + "[LastFrontier] " + name + " 님이 탈락했습니다.");
    }
    if (result.changed() && result.outcome().isTerminal()) {
      announceAndScheduleEnd(result.outcome());
    }
    return result;
  }

  public void applyEliminatedPlayerState(Player player) {
    teamCoordinator.applyEliminatedPlayerState(player);
  }

  /** Schedules a one-tick recovery for an unexpected real death before result shutdown runs. */
  public void scheduleDeathRecovery(Player player) {
    scheduleDeathRecovery(player, () -> teamCoordinator.applyEliminatedPlayerState(player));
  }

  /** Respawns a player after an unexpected real death, then restores the resolved match state. */
  public void scheduleDeathRecovery(Player player, Runnable recoveryAction) {
    Objects.requireNonNull(recoveryAction, "recoveryAction");
    RegisteredBukkitTask recoveryTask = new RegisteredBukkitTask();
    taskRegistry.register(recoveryTask);
    try {
      BukkitTask bukkitTask =
          Bukkit.getScheduler()
              .runTask(
                  plugin,
                  () -> {
                    taskRegistry.unregister(recoveryTask);
                    if (!player.isOnline()) {
                      return;
                    }
                    if (player.isDead()) {
                      player.spigot().respawn();
                    }
                    recoveryAction.run();
                  });
      recoveryTask.bind(bukkitTask);
    } catch (RuntimeException exception) {
      taskRegistry.unregister(recoveryTask);
      throw exception;
    }
  }

  public String statusSummary() {
    MatchOutcome outcome = service.getOutcome();
    String winner =
        outcome.type() == MatchOutcomeType.VICTORY
            ? ", winner=" + outcome.winningTeamId()
            : "";
    return "result="
        + outcome.type()
        + winner
        + ", alive="
        + outcome.aliveParticipantCount()
        + ", end-delay="
        + settings.endDelaySeconds()
        + "s";
  }

  public MatchOutcome getOutcome() {
    return service.getOutcome();
  }

  public MatchOutcome resolveTimeLimit(java.util.Map<UUID, Double> remainingHealthRatios) {
    MatchOutcome outcome = timeoutResolver.resolve(participants.all(), remainingHealthRatios);
    if (service.forceOutcome(outcome)) {
      announceAndScheduleEnd(outcome);
    }
    return service.getOutcome();
  }

  public int getEndDelaySeconds() {
    return settings.endDelaySeconds();
  }

  private void announceAndScheduleEnd(MatchOutcome outcome) {
    if (gameManager == null) {
      throw new IllegalStateException("Game manager is not bound");
    }

    try {
      resultListener.accept(outcome);
    } catch (RuntimeException exception) {
      plugin.getLogger().log(
          Level.WARNING, "Result UI failed without interrupting match shutdown.", exception);
    }

    Bukkit.broadcastMessage(
        ChatColor.GOLD + "[LastFrontier] " + GameFlowMessages.resultTitle(outcome));
    int endDelaySeconds = settings.endDelaySeconds();
    if (endDelaySeconds > 0) {
      Bukkit.broadcastMessage(GameAnnouncementFormatter.lobbyReturnCountdown(endDelaySeconds));
    }

    RegisteredBukkitTask registeredTask = new RegisteredBukkitTask();
    endingTask = taskRegistry.register(registeredTask);
    try {
      BukkitTask bukkitTask;
      if (endDelaySeconds <= 0) {
        bukkitTask =
            Bukkit.getScheduler()
                .runTask(plugin, () -> finishGameAfterCountdown(registeredTask));
      } else {
        int[] remainingSeconds = {endDelaySeconds};
        bukkitTask =
            Bukkit.getScheduler()
                .runTaskTimer(
                    plugin,
                    () -> {
                      remainingSeconds[0]--;
                      if (remainingSeconds[0] <= 0) {
                        finishGameAfterCountdown(registeredTask);
                        return;
                      }
                      Bukkit.broadcastMessage(
                          GameAnnouncementFormatter.lobbyReturnCountdown(remainingSeconds[0]));
                    },
                    20L,
                    20L);
      }
      registeredTask.bind(bukkitTask);
    } catch (RuntimeException exception) {
      endingTask = null;
      taskRegistry.unregister(registeredTask);
      throw exception;
    }
  }

  private void finishGameAfterCountdown(RegisteredBukkitTask registeredTask) {
    taskRegistry.unregister(registeredTask);
    if (endingTask == registeredTask) {
      endingTask = null;
    }
    registeredTask.cancel();
    try {
      gameManager.stopGame();
    } catch (RuntimeException exception) {
      plugin
          .getLogger()
          .log(Level.SEVERE, "Failed to stop and restore the finished game.", exception);
    }
  }

  private void cancelEndingTask() {
    if (endingTask == null) {
      return;
    }
    RegisteredBukkitTask pending = endingTask;
    endingTask = null;
    taskRegistry.unregister(pending);
    pending.cancel();
  }

  private static final class RegisteredBukkitTask implements GameTaskRegistry.CancellableTask {

    private BukkitTask delegate;

    void bind(BukkitTask delegate) {
      this.delegate = Objects.requireNonNull(delegate, "delegate");
    }

    @Override
    public void cancel() {
      if (delegate != null) {
        delegate.cancel();
      }
    }
  }
}
