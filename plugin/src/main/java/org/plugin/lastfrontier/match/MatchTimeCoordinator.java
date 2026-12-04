package org.plugin.lastfrontier.match;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.logging.Level;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;
import org.plugin.lastfrontier.combat.ManagedEnvironmentalDamageApplier;
import org.plugin.lastfrontier.combat.ManagedEnvironmentalDamageEvent;
import org.plugin.lastfrontier.game.GameTaskRegistry;
import org.plugin.lastfrontier.participant.Participant;
import org.plugin.lastfrontier.participant.ParticipantRegistry;
import org.plugin.lastfrontier.participant.ParticipantState;

/** Runs the hard match clock, global sudden-death damage and final timeout resolution. */
public final class MatchTimeCoordinator {

  private final JavaPlugin plugin;
  private final MatchTimeSettings settings;
  private final ParticipantRegistry participants;
  private final MatchCoordinator matchCoordinator;
  private final GameTaskRegistry taskRegistry;
  private final ManagedEnvironmentalDamageApplier damageApplier =
      new ManagedEnvironmentalDamageApplier();
  private MatchTimeRuntime runtime;
  private MatchTimeUpdate update;
  private MatchTicker ticker;
  private boolean prepared;

  public MatchTimeCoordinator(
      JavaPlugin plugin,
      MatchTimeSettings settings,
      ParticipantRegistry participants,
      MatchCoordinator matchCoordinator,
      GameTaskRegistry taskRegistry) {
    this.plugin = Objects.requireNonNull(plugin, "plugin");
    this.settings = Objects.requireNonNull(settings, "settings");
    this.participants = Objects.requireNonNull(participants, "participants");
    this.matchCoordinator = Objects.requireNonNull(matchCoordinator, "matchCoordinator");
    this.taskRegistry = Objects.requireNonNull(taskRegistry, "taskRegistry");
  }

  public void prepareGame() {
    if (prepared) {
      throw new IllegalStateException("Match time runtime is already prepared");
    }
    runtime = new MatchTimeRuntime(settings);
    update = runtime.snapshot();
    prepared = true;
  }

  public void startGame() {
    if (!prepared || ticker != null) {
      return;
    }
    MatchTicker newTicker = new MatchTicker();
    ticker = newTicker;
    taskRegistry.register(newTicker);
    newTicker.schedule();
  }

  public void resetGame() {
    if (ticker != null) {
      ticker.cancel();
    }
    runtime = null;
    update = null;
    ticker = null;
    prepared = false;
  }

  public MatchTimeUiState uiState() {
    if (!prepared || update == null) {
      return MatchTimeUiState.inactive();
    }
    return new MatchTimeUiState(
        update.suddenDeath(), update.remainingSeconds(), update.damagePercent());
  }

  public String statusSummary() {
    return "time-limit="
        + settings.maximumDurationSeconds()
        + "s, sudden-death="
        + settings.suddenDeathStartSeconds()
        + "s, elapsed="
        + (update == null ? 0 : update.elapsedSeconds())
        + "s";
  }

  private void tickSecond() {
    if (matchCoordinator.getOutcome().isTerminal()) {
      if (ticker != null) {
        ticker.cancel();
      }
      return;
    }
    update = runtime.advance();
    if (update.suddenDeathStarted()) {
      announceSuddenDeath();
    }
    if (update.hardLimitReached()) {
      if (ticker != null) {
        ticker.cancel();
      }
      matchCoordinator.resolveTimeLimit(remainingHealthRatios());
    }
  }

  private void applySuddenDeathDamage() {
    if (update == null || !update.suddenDeath() || update.hardLimitReached()) {
      return;
    }
    double intervalScale = settings.damageIntervalTicks() / 20.0;
    for (Participant participant : participants.all()) {
      if (matchCoordinator.getOutcome().isTerminal()) {
        break;
      }
      if (!participant.isConnected()
          || (participant.getState() != ParticipantState.ALIVE
              && participant.getState() != ParticipantState.DOWNED)) {
        continue;
      }
      Player player = Bukkit.getPlayer(participant.getUniqueId());
      if (player == null || !player.isOnline() || player.isDead()) {
        continue;
      }
      AttributeInstance maximumHealth = player.getAttribute(Attribute.GENERIC_MAX_HEALTH);
      double maximum = maximumHealth == null ? 20.0 : maximumHealth.getValue();
      double damage = maximum * update.damagePercent() / 100.0 * intervalScale;
      damageApplier.apply(player, damage, ManagedEnvironmentalDamageEvent.Source.SUDDEN_DEATH);
    }
  }

  private Map<UUID, Double> remainingHealthRatios() {
    Map<UUID, Double> result = new LinkedHashMap<>();
    for (Participant participant : participants.all()) {
      Player player = Bukkit.getPlayer(participant.getUniqueId());
      if (player == null || !player.isOnline() || player.isDead()) {
        result.put(participant.getUniqueId(), 0.0);
        continue;
      }
      AttributeInstance maximumHealth = player.getAttribute(Attribute.GENERIC_MAX_HEALTH);
      double maximum = maximumHealth == null ? 20.0 : maximumHealth.getValue();
      result.put(
          participant.getUniqueId(),
          maximum <= 0.0 ? 0.0 : Math.max(0.0, Math.min(1.0, player.getHealth() / maximum)));
    }
    return result;
  }

  private void announceSuddenDeath() {
    Bukkit.broadcastMessage(
        ChatColor.RED + "( LastFrontier ) " + ChatColor.WHITE + "서든데스가 시작되었습니다!");
    for (Participant participant : participants.all()) {
      Player player = Bukkit.getPlayer(participant.getUniqueId());
      if (player != null && player.isOnline()) {
        player.sendTitle(
            ChatColor.DARK_RED + "서든데스",
            ChatColor.WHITE + hardLimitLabel() + "이 되면 경기가 종료됩니다!",
            10,
            60,
            10);
      }
    }
  }

  private String hardLimitLabel() {
    if (settings.maximumDurationSeconds() % 60 == 0) {
      return settings.maximumDurationSeconds() / 60 + "분";
    }
    return settings.maximumDurationSeconds() + "초";
  }

  private final class MatchTicker implements Runnable, GameTaskRegistry.CancellableTask {
    private BukkitTask task;
    private int accumulatedTicks;
    private boolean cancelled;

    private void schedule() {
      task =
          Bukkit.getScheduler()
              .runTaskTimer(
                  plugin, this, settings.damageIntervalTicks(), settings.damageIntervalTicks());
    }

    @Override
    public void run() {
      try {
        accumulatedTicks += settings.damageIntervalTicks();
        while (accumulatedTicks >= 20) {
          accumulatedTicks -= 20;
          tickSecond();
        }
        applySuddenDeathDamage();
      } catch (RuntimeException exception) {
        plugin
            .getLogger()
            .log(Level.SEVERE, "Match time runtime failed without stopping the game.", exception);
      }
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
