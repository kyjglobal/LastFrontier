package org.plugin.lastfrontier.resource;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.SoundCategory;
import org.bukkit.block.Block;
import org.bukkit.block.Chest;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;
import org.plugin.lastfrontier.game.GameTaskRegistry;
import org.plugin.lastfrontier.participant.Participant;
import org.plugin.lastfrontier.participant.ParticipantRegistry;
import org.plugin.lastfrontier.participant.ParticipantState;

/** Renders and owns the non-damaging red smoke plume above active supply chests. */
final class SupplySignalCoordinator {

  private final JavaPlugin plugin;
  private final SupplySignalSettings settings;
  private final GameTaskRegistry taskRegistry;
  private final ParticipantRegistry participants;
  private final NamespacedKey supplyMarker;
  private final List<Particle.DustOptions> dustOptions;
  private final Set<SupplySignalTask> activeSignals = new LinkedHashSet<>();

  SupplySignalCoordinator(
      JavaPlugin plugin,
      SupplySignalSettings settings,
      GameTaskRegistry taskRegistry,
      ParticipantRegistry participants,
      NamespacedKey supplyMarker) {
    this.plugin = Objects.requireNonNull(plugin, "plugin");
    this.settings = Objects.requireNonNull(settings, "settings");
    this.taskRegistry = Objects.requireNonNull(taskRegistry, "taskRegistry");
    this.participants = Objects.requireNonNull(participants, "participants");
    this.supplyMarker = Objects.requireNonNull(supplyMarker, "supplyMarker");
    this.dustOptions =
        settings.layers().stream().map(layer -> layer.dust(settings.dustSize())).toList();
  }

  void start(Location chestLocation) {
    if (!settings.enabled()) {
      return;
    }
    SupplySignalTask signal = new SupplySignalTask(chestLocation.clone());
    activeSignals.add(signal);
    taskRegistry.register(signal);
    try {
      signal.playArrival();
      signal.schedule();
    } catch (RuntimeException exception) {
      signal.cancel();
      throw exception;
    }
  }

  void reset() {
    RuntimeException failure = null;
    for (SupplySignalTask signal : new ArrayList<>(activeSignals)) {
      try {
        signal.cancel();
      } catch (RuntimeException exception) {
        if (failure == null) {
          failure = exception;
        } else {
          failure.addSuppressed(exception);
        }
      }
    }
    activeSignals.clear();
    if (failure != null) {
      throw failure;
    }
  }

  int activeCount() {
    return activeSignals.size();
  }

  private List<Player> eligiblePlayers(Location source, boolean limitDistance) {
    double maximumDistanceSquared = settings.renderDistance() * settings.renderDistance();
    List<Player> players = new ArrayList<>();
    for (Participant participant : participants.all()) {
      if (!participant.isConnected() || !canSeeSignal(participant.getState())) {
        continue;
      }
      Player player = Bukkit.getPlayer(participant.getUniqueId());
      if (player == null
          || !player.isOnline()
          || !player.getWorld().equals(source.getWorld())
          || (limitDistance
              && player.getLocation().distanceSquared(source) > maximumDistanceSquared)) {
        continue;
      }
      players.add(player);
    }
    return players;
  }

  private boolean canSeeSignal(ParticipantState state) {
    return state == ParticipantState.ALIVE || state == ParticipantState.DOWNED;
  }

  private final class SupplySignalTask implements Runnable, GameTaskRegistry.CancellableTask {

    private final Location chestLocation;
    private final double phase;
    private BukkitTask task;
    private long elapsedTicks;
    private long nextSmokeTicks;
    private boolean cancelled;

    SupplySignalTask(Location chestLocation) {
      this.chestLocation = chestLocation;
      this.phase =
          Math.floorMod(
                  Objects.hash(
                      chestLocation.getBlockX(),
                      chestLocation.getBlockY(),
                      chestLocation.getBlockZ()),
                  360)
              * Math.PI
              / 180.0;
    }

    void schedule() {
      task = Bukkit.getScheduler().runTaskTimer(plugin, this, 1L, settings.intervalTicks());
    }

    void playArrival() {
      Particle.DustOptions burstDust = dustOptions.get(0);
      Location burstCenter = chestLocation.clone().add(0.5, 1.3, 0.5);
      double spread = settings.burstRadius() / 2.0;
      for (Player player : eligiblePlayers(chestLocation, false)) {
        player.playSound(
            player.getLocation(),
            settings.spawnSound(),
            SoundCategory.MASTER,
            settings.soundVolume(),
            settings.soundPitch());
        if (player.getLocation().distanceSquared(chestLocation)
            <= settings.renderDistance() * settings.renderDistance()) {
          player.spawnParticle(
              Particle.REDSTONE,
              burstCenter,
              settings.burstParticles(),
              spread,
              0.8,
              spread,
              0.0,
              burstDust);
        }
      }
    }

    @Override
    public void run() {
      if (settings.isExpired(elapsedTicks) || !isUsableSupply()) {
        cancel();
        return;
      }
      renderDust();
      if (settings.smokeParticles() > 0
          && elapsedTicks >= nextSmokeTicks) {
        renderSmoke();
        nextSmokeTicks = elapsedTicks + settings.smokeIntervalTicks();
      }
      elapsedTicks += settings.intervalTicks();
    }

    private void renderDust() {
      double time = elapsedTicks / 20.0;
      double maximumHeight = settings.maximumHeight();
      List<Player> viewers = eligiblePlayers(chestLocation, true);
      for (int index = 0; index < settings.layers().size(); index++) {
        SupplySignalLayer layer = settings.layers().get(index);
        int particles = settings.particlesFor(layer, elapsedTicks);
        if (particles <= 0) {
          continue;
        }
        double heightRatio = layer.centerHeight() / maximumHeight;
        double windX =
            Math.sin(time * 0.65 + phase) * settings.windStrength() * heightRatio;
        double windZ =
            Math.cos(time * 0.47 + phase * 0.7) * settings.windStrength() * heightRatio;
        double horizontalSpread = layer.radius() / 2.0;
        Location center =
            chestLocation
                .clone()
                .add(0.5 + windX, 1.0 + layer.centerHeight(), 0.5 + windZ);
        Particle.DustOptions dust = dustOptions.get(index);
        for (Player viewer : viewers) {
          viewer.spawnParticle(
              Particle.REDSTONE,
              center,
              particles,
              horizontalSpread,
              layer.verticalSpread(),
              horizontalSpread,
              0.0,
              dust);
        }
      }
    }

    private void renderSmoke() {
      Location source = chestLocation.clone().add(0.5, 1.1, 0.5);
      for (Player viewer : eligiblePlayers(chestLocation, true)) {
        viewer.spawnParticle(
            Particle.CAMPFIRE_SIGNAL_SMOKE,
            source,
            settings.smokeParticles(),
            0.2,
            0.1,
            0.2,
            0.01);
      }
    }

    private boolean isUsableSupply() {
      Block block = chestLocation.getBlock();
      if (!(block.getState() instanceof Chest chest)
          || !chest
              .getPersistentDataContainer()
              .has(supplyMarker, PersistentDataType.BYTE)) {
        return false;
      }
      return !settings.stopWhenEmpty() || !isEmpty(chest);
    }

    private boolean isEmpty(Chest chest) {
      for (ItemStack item : chest.getBlockInventory().getContents()) {
        if (item != null && !item.getType().isAir() && item.getAmount() > 0) {
          return false;
        }
      }
      return true;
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
      activeSignals.remove(this);
      taskRegistry.unregister(this);
    }
  }
}
