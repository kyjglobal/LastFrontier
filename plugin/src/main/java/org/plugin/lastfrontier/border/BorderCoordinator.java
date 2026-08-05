package org.plugin.lastfrontier.border;

import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.Random;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.WorldBorder;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;
import org.plugin.lastfrontier.combat.ManagedEnvironmentalDamageApplier;
import org.plugin.lastfrontier.combat.ManagedEnvironmentalDamageEvent;
import org.plugin.lastfrontier.game.GameTaskRegistry;
import org.plugin.lastfrontier.game.GameTaskRegistry.CancellableTask;
import org.plugin.lastfrontier.message.GameAnnouncementFormatter;
import org.bukkit.plugin.java.JavaPlugin;
import org.plugin.lastfrontier.participant.Participant;
import org.plugin.lastfrontier.participant.ParticipantRegistry;
import org.plugin.lastfrontier.participant.ParticipantState;

/** Applies the pure border plan to Bukkit and guarantees restoration after each game. */
public final class BorderCoordinator {

  private final JavaPlugin plugin;
  private final Logger logger;
  private final String worldName;
  private final BorderSettings settings;
  private final GameTaskRegistry taskRegistry;
  private final ParticipantRegistry participants;
  private final Random random;
  private final BorderPlanner planner = new BorderPlanner();
  private final BorderDamageModel damageModel = new BorderDamageModel();
  private final BorderParticleRenderer particleRenderer;
  private final BorderClientStateFactory clientStateFactory = new BorderClientStateFactory();
  private final BorderClientSynchronizer clientSynchronizer;
  private final ManagedEnvironmentalDamageApplier damageApplier =
      new ManagedEnvironmentalDamageApplier();
  private World world;
  private WorldBorderSnapshot originalBorder;
  private BorderRuntime runtime;
  private BorderTicker ticker;
  private BorderDamageTicker damageTicker;
  private BorderParticleTicker particleTicker;
  private Runnable stageChangeListener = () -> {};
  private boolean prepared;

  public BorderCoordinator(
      JavaPlugin plugin,
      String worldName,
      BorderSettings settings,
      GameTaskRegistry taskRegistry,
      ParticipantRegistry participants,
      Random random) {
    this.plugin = Objects.requireNonNull(plugin, "plugin");
    this.logger = plugin.getLogger();
    this.worldName = Objects.requireNonNull(worldName, "worldName");
    this.settings = Objects.requireNonNull(settings, "settings");
    this.taskRegistry = Objects.requireNonNull(taskRegistry, "taskRegistry");
    this.participants = Objects.requireNonNull(participants, "participants");
    this.random = Objects.requireNonNull(random, "random");
    this.particleRenderer = new BorderParticleRenderer(settings.particleWall());
    this.clientSynchronizer = BorderClientSynchronizerFactory.create(plugin);
  }

  public void prepareGame() {
    prepareGame(null);
  }

  public void prepareGame(BorderPoint initialCenter) {
    if (prepared) {
      throw new IllegalStateException("Border runtime is already prepared");
    }
    world = Bukkit.getWorld(worldName);
    if (world == null) {
      throw new IllegalStateException("Configured game world is not loaded: " + worldName);
    }

    WorldBorder border = world.getWorldBorder();
    originalBorder = WorldBorderSnapshot.capture(border);
    logger.info("Captured previous world border: " + originalBorder);
    runtime =
        new BorderRuntime(
            initialCenter == null
                ? planner.create(settings, random)
                : planner.create(settings, random, initialCenter));
    prepared = true;

    BorderUpdate initial = runtime.snapshot();
    border.setCenter(initial.center().x(), initial.center().z());
    border.setSize(initial.currentSize());
    border.setWarningDistance(settings.warningDistance());
    border.setWarningTime(settings.warningTimeSeconds());
    border.setDamageBuffer(0.0);
    border.setDamageAmount(0.0);
    logger.info("World border prepared. " + statusSummary());
  }

  public void startGame() {
    requirePrepared();
    if (damageTicker != null) {
      throw new IllegalStateException("World border damage ticker is already running");
    }
    BorderDamageTicker newDamageTicker = new BorderDamageTicker();
    damageTicker = newDamageTicker;
    taskRegistry.register(newDamageTicker);
    try {
      newDamageTicker.schedule();
    } catch (RuntimeException exception) {
      newDamageTicker.cancel();
      throw exception;
    }
    if (settings.particleWall().enabled()) {
      BorderParticleTicker newParticleTicker = new BorderParticleTicker();
      particleTicker = newParticleTicker;
      taskRegistry.register(newParticleTicker);
      try {
        newParticleTicker.schedule();
      } catch (RuntimeException exception) {
        newParticleTicker.cancel();
        newDamageTicker.cancel();
        throw exception;
      }
    }
    if (runtime.snapshot().isComplete()) {
      logger.info(
          "World border plan has a single stage; outside damage and particle rendering remain active.");
      return;
    }
    if (ticker != null) {
      throw new IllegalStateException("World border ticker is already running");
    }
    BorderTicker newTicker = new BorderTicker();
    ticker = newTicker;
    taskRegistry.register(newTicker);
    try {
      newTicker.schedule();
    } catch (RuntimeException exception) {
      newTicker.cancel();
      if (particleTicker != null) {
        particleTicker.cancel();
      }
      newDamageTicker.cancel();
      throw exception;
    }
    logger.info("World border timer started. " + statusSummary());
  }

  public boolean forceNextStage() {
    requirePrepared();
    Optional<BorderUpdate> forced = runtime.forceAdvance();
    if (forced.isEmpty()) {
      return false;
    }
    BorderUpdate update = forced.get();
    logger.info("World border was forced to the next stage. " + statusSummary());
    notifyStageChanged();
    if (update.isComplete() && ticker != null) {
      ticker.cancel();
    }
    return true;
  }

  public void resetGame() {
    RuntimeException failure = null;
    WorldBorderSnapshot borderToRestore = originalBorder;
    if (ticker != null) {
      try {
        ticker.cancel();
      } catch (RuntimeException exception) {
        failure = exception;
      }
    }
    if (damageTicker != null) {
      try {
        damageTicker.cancel();
      } catch (RuntimeException exception) {
        if (failure == null) {
          failure = exception;
        } else {
          failure.addSuppressed(exception);
        }
      }
    }
    if (particleTicker != null) {
      try {
        particleTicker.cancel();
      } catch (RuntimeException exception) {
        if (failure == null) {
          failure = exception;
        } else {
          failure.addSuppressed(exception);
        }
      }
    }
    if (prepared && world != null && originalBorder != null) {
      try {
        originalBorder.restore(world.getWorldBorder());
      } catch (RuntimeException exception) {
        if (failure == null) {
          failure = exception;
        } else {
          failure.addSuppressed(exception);
        }
      }
    }

    ticker = null;
    damageTicker = null;
    particleTicker = null;
    runtime = null;
    originalBorder = null;
    world = null;
    prepared = false;
    logger.info(
        "World border runtime was reset and the previous border was restored: "
            + borderToRestore);
    if (failure != null) {
      throw failure;
    }
  }

  public BorderPoint getInitialCenter() {
    requirePrepared();
    BorderUpdate update = runtime.snapshot();
    if (update.stageNumber() != 1) {
      throw new IllegalStateException(
          "Initial border center is only available during preparation");
    }
    return update.center();
  }

  public String statusSummary() {
    if (!prepared || runtime == null) {
      return "border=inactive";
    }
    BorderUpdate status = runtime.snapshot();
    long remainingSeconds =
        (status.remainingTicks() + BorderRuntime.TICKS_PER_SECOND - 1L)
            / BorderRuntime.TICKS_PER_SECOND;
    String next =
        runtime
            .nextTarget()
            .map(
                target ->
                    String.format(
                        Locale.ROOT,
                        "next=(%.1f,%.1f)/%.1f",
                        target.center().x(),
                        target.center().z(),
                        target.stage().size()))
            .orElse("next=none");
    return String.format(
        Locale.ROOT,
        "border=%d/%d %s size=%.1f center=(%.1f,%.1f) remaining=%ds damage=%.3f%%+%.2f%%/quarter wall=%s sync=%s %s",
        status.stageNumber(),
        status.stageCount(),
        status.phase(),
        status.currentSize(),
        status.center().x(),
        status.center().z(),
        remainingSeconds,
        damageStage(status).outsideDamagePercent(),
        settings.distanceDamagePercentPerQuarter(),
        settings.particleWall().enabled() ? "particles" : "off",
        clientSynchronizer.implementationName(),
        next);
  }

  /** Resends the full border after world-change packets have reached each participant. */
  public void synchronizeParticipantsNextTick() {
    requirePrepared();
    Bukkit.getScheduler()
        .runTask(
            plugin,
            () -> {
              if (prepared && runtime != null && world != null) {
                synchronizeParticipants();
              }
            });
  }

  /** Resends the full border to a reconnecting participant after the join is complete. */
  public void synchronizePlayerNextTick(Player player) {
    Objects.requireNonNull(player, "player");
    Bukkit.getScheduler()
        .runTask(
            plugin,
            () -> {
              if (prepared && runtime != null && world != null) {
                synchronizePlayer(player);
              }
            });
  }

  public Optional<BorderUiState> uiState() {
    if (!prepared || runtime == null) {
      return Optional.empty();
    }
    BorderUpdate update = runtime.snapshot();
    long remainingSeconds =
        (update.remainingTicks() + BorderRuntime.TICKS_PER_SECOND - 1L)
            / BorderRuntime.TICKS_PER_SECOND;
    int stageIndex = update.stageNumber() - 1;
    int totalTicks =
        switch (update.phase()) {
          case WAITING -> settings.stages().get(stageIndex).waitSeconds()
              * BorderRuntime.TICKS_PER_SECOND;
          case SHRINKING -> settings.stages().get(stageIndex).shrinkSeconds()
              * BorderRuntime.TICKS_PER_SECOND;
          case COMPLETE -> 0;
        };
    double remainingProgress =
        totalTicks == 0 ? 1.0 : (double) update.remainingTicks() / totalTicks;
    Optional<BorderZone> nextZone =
        runtime
            .nextTarget()
            .map(target -> new BorderZone(target.center(), target.stage().size()));
    return Optional.of(
        new BorderUiState(
            update.stageNumber(),
            update.stageCount(),
            update.phase(),
            remainingSeconds,
            remainingProgress,
            settings.stages().get(stageIndex).size(),
            new BorderZone(update.center(), update.currentSize()),
            nextZone));
  }

  public void bindStageChangeListener(Runnable listener) {
    stageChangeListener = Objects.requireNonNull(listener, "listener");
  }

  private boolean tickBorder() {
    BorderUpdate update = runtime.tick();
    if (update.transitionStarted()) {
      Bukkit.broadcastMessage(GameAnnouncementFormatter.borderShrinking());
      logger.info(
          "World border transition started toward size "
              + update.transitionTargetSize()
              + " over "
              + update.transitionSeconds()
              + " seconds.");
    }
    if (update.stageChanged()) {
      logger.info("World border entered stage " + update.stageNumber() + ". " + statusSummary());
      notifyStageChanged();
    }
    if (update.isComplete()) {
      logger.info("World border reached its final stage. Automatic progression stopped.");
    }
    return update.isComplete();
  }

  private void synchronizeParticipants() {
    for (Participant participant : participants.all()) {
      Player player = Bukkit.getPlayer(participant.getUniqueId());
      if (player != null && player.isOnline()) {
        synchronizePlayer(player);
      }
    }
  }

  private void synchronizePlayer(Player player) {
    if (!player.isOnline() || world == null || !player.getWorld().equals(world)) {
      return;
    }
    try {
      clientSynchronizer.synchronize(player, clientStateFactory.create(world.getWorldBorder()));
    } catch (RuntimeException exception) {
      logger.log(
          Level.WARNING,
          "Failed to synchronize the world border for " + player.getName() + '.',
          exception);
    }
  }

  private void tickDamage() {
    BorderUpdate update = runtime.snapshot();
    BorderZone zone = new BorderZone(update.center(), update.currentSize());
    BorderStage stage = damageStage(update);
    for (Participant participant : participants.all()) {
      if (!participant.isConnected()
          || (participant.getState() != ParticipantState.ALIVE
              && participant.getState() != ParticipantState.DOWNED)) {
        continue;
      }
      Player player = Bukkit.getPlayer(participant.getUniqueId());
      if (player == null
          || !player.isOnline()
          || player.isDead()
          || !player.getWorld().equals(world)) {
        continue;
      }
      double outsideDistance =
          zone.outsideDistance(player.getLocation().getX(), player.getLocation().getZ());
      if (outsideDistance <= 0.0) {
        continue;
      }
      AttributeInstance maximumHealth = player.getAttribute(Attribute.GENERIC_MAX_HEALTH);
      double maximum = maximumHealth == null ? 20.0 : maximumHealth.getValue();
      double damage =
          damageModel.damageAmount(
              maximum,
              settings.damageIntervalTicks(),
              stage.outsideDamagePercent(),
              settings.distanceDamagePercentPerQuarter(),
              update.currentSize(),
              outsideDistance);
      damageApplier.apply(
          player, damage, ManagedEnvironmentalDamageEvent.Source.BORDER);
    }
  }

  private void tickParticles() {
    BorderUpdate update = runtime.snapshot();
    BorderZone zone = new BorderZone(update.center(), update.currentSize());
    for (Participant participant : participants.all()) {
      if (!participant.isConnected()
          || (participant.getState() != ParticipantState.ALIVE
              && participant.getState() != ParticipantState.DOWNED)) {
        continue;
      }
      Player player = Bukkit.getPlayer(participant.getUniqueId());
      if (player == null
          || !player.isOnline()
          || player.isDead()
          || !player.getWorld().equals(world)) {
        continue;
      }
      particleRenderer.render(player, zone);
    }
  }

  private BorderStage damageStage(BorderUpdate update) {
    int stageIndex = update.stageNumber() - 1;
    if (update.phase() == BorderPhase.SHRINKING && stageIndex + 1 < settings.stages().size()) {
      stageIndex++;
    }
    return settings.stages().get(stageIndex);
  }

  private void notifyStageChanged() {
    try {
      stageChangeListener.run();
    } catch (RuntimeException exception) {
      logger.log(Level.WARNING, "Border stage listener failed; border progression continues.", exception);
    }
  }

  private void requirePrepared() {
    if (!prepared || runtime == null || world == null) {
      throw new IllegalStateException("World border is not active");
    }
  }

  private final class BorderTicker implements Runnable, CancellableTask {

    private BukkitTask task;
    private boolean cancelled;

    void schedule() {
      task = Bukkit.getScheduler().runTaskTimer(plugin, this, 1L, 1L);
    }

    @Override
    public void run() {
      try {
        if (tickBorder()) {
          cancel();
        }
      } catch (RuntimeException exception) {
        cancel();
        logger.log(Level.SEVERE, "World border timer stopped after an unexpected error.", exception);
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

  private final class BorderDamageTicker implements Runnable, CancellableTask {

    private BukkitTask task;
    private boolean cancelled;

    void schedule() {
      task =
          Bukkit.getScheduler()
              .runTaskTimer(
                  plugin,
                  this,
                  settings.damageIntervalTicks(),
                  settings.damageIntervalTicks());
    }

    @Override
    public void run() {
      try {
        tickDamage();
      } catch (RuntimeException exception) {
        cancel();
        logger.log(
            Level.SEVERE,
            "World border damage timer stopped after an unexpected error.",
            exception);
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
      if (damageTicker == this) {
        damageTicker = null;
      }
    }
  }

  private final class BorderParticleTicker implements Runnable, CancellableTask {

    private BukkitTask task;
    private boolean cancelled;

    void schedule() {
      task =
          Bukkit.getScheduler()
              .runTaskTimer(
                  plugin,
                  this,
                  1L,
                  settings.particleWall().intervalTicks());
    }

    @Override
    public void run() {
      try {
        tickParticles();
      } catch (RuntimeException exception) {
        cancel();
        logger.log(
            Level.SEVERE,
            "World border particle timer stopped after an unexpected error.",
            exception);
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
      if (particleTicker == this) {
        particleTicker = null;
      }
    }
  }
}
