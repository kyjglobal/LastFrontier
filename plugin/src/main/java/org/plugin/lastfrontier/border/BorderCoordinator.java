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
import org.bukkit.scheduler.BukkitTask;
import org.plugin.lastfrontier.game.GameTaskRegistry;
import org.plugin.lastfrontier.game.GameTaskRegistry.CancellableTask;
import org.plugin.lastfrontier.message.GameAnnouncementFormatter;
import org.bukkit.plugin.java.JavaPlugin;

/** Applies the pure border plan to Bukkit and guarantees restoration after each game. */
public final class BorderCoordinator {

  private final JavaPlugin plugin;
  private final Logger logger;
  private final String worldName;
  private final BorderSettings settings;
  private final GameTaskRegistry taskRegistry;
  private final Random random;
  private final BorderPlanner planner = new BorderPlanner();
  private World world;
  private WorldBorderSnapshot originalBorder;
  private BorderRuntime runtime;
  private BorderTicker ticker;
  private Runnable stageChangeListener = () -> {};
  private boolean prepared;

  public BorderCoordinator(
      JavaPlugin plugin,
      String worldName,
      BorderSettings settings,
      GameTaskRegistry taskRegistry,
      Random random) {
    this.plugin = Objects.requireNonNull(plugin, "plugin");
    this.logger = plugin.getLogger();
    this.worldName = Objects.requireNonNull(worldName, "worldName");
    this.settings = Objects.requireNonNull(settings, "settings");
    this.taskRegistry = Objects.requireNonNull(taskRegistry, "taskRegistry");
    this.random = Objects.requireNonNull(random, "random");
  }

  public void prepareGame() {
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
    runtime = new BorderRuntime(planner.create(settings, random));
    prepared = true;

    BorderUpdate initial = runtime.snapshot();
    border.setCenter(initial.center().x(), initial.center().z());
    border.setSize(initial.currentSize());
    border.setWarningDistance(settings.warningDistance());
    border.setWarningTime(settings.warningTimeSeconds());
    border.setDamageBuffer(settings.damageBuffer());
    border.setDamageAmount(settings.damageAmount());
    logger.info("World border prepared. " + statusSummary());
  }

  public void startGame() {
    requirePrepared();
    if (runtime.snapshot().isComplete()) {
      logger.info("World border plan has a single stage and is already complete.");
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
    WorldBorder border = world.getWorldBorder();
    border.setCenter(update.center().x(), update.center().z());
    border.setSize(update.currentSize());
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
        "border=%d/%d %s size=%.1f center=(%.1f,%.1f) remaining=%ds %s",
        status.stageNumber(),
        status.stageCount(),
        status.phase(),
        status.currentSize(),
        status.center().x(),
        status.center().z(),
        remainingSeconds,
        next);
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
    WorldBorder border = world.getWorldBorder();
    if (update.transitionStarted()) {
      if (update.transitionSeconds() == 0) {
        border.setSize(update.transitionTargetSize());
      } else {
        border.setSize(update.transitionTargetSize(), update.transitionSeconds());
      }
      Bukkit.broadcastMessage(GameAnnouncementFormatter.borderShrinking());
      logger.info(
          "World border transition started toward size "
              + update.transitionTargetSize()
              + " over "
              + update.transitionSeconds()
              + " seconds.");
    }
    if (update.phase() == BorderPhase.SHRINKING || update.stageChanged()) {
      border.setCenter(update.center().x(), update.center().z());
    }
    if (update.stageChanged()) {
      border.setSize(update.currentSize());
      logger.info("World border entered stage " + update.stageNumber() + ". " + statusSummary());
      notifyStageChanged();
    }
    if (update.isComplete()) {
      logger.info("World border reached its final stage. Automatic progression stopped.");
    }
    return update.isComplete();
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
}
