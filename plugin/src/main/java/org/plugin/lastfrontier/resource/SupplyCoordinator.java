package org.plugin.lastfrontier.resource;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Random;
import java.util.logging.Level;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.HeightMap;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.Chest;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scheduler.BukkitTask;
import org.plugin.lastfrontier.border.BorderCoordinator;
import org.plugin.lastfrontier.border.BorderPoint;
import org.plugin.lastfrontier.border.BorderUiState;
import org.plugin.lastfrontier.border.BorderZone;
import org.plugin.lastfrontier.game.GameTaskRegistry;

/** Creates configured supply chests on safe terrain and cleans up game-owned blocks. */
public final class SupplyCoordinator {

  private final JavaPlugin plugin;
  private final String worldName;
  private final SupplySettings settings;
  private final BorderCoordinator borderCoordinator;
  private final GameTaskRegistry taskRegistry;
  private final Random random;
  private final SupplyLocationPlanner locationPlanner = new SupplyLocationPlanner();
  private final SupplyLootGenerator lootGenerator = new SupplyLootGenerator();
  private final NamespacedKey supplyMarker;
  private final List<Location> createdSupplies = new ArrayList<>();
  private Location lastLocation;
  private List<SupplyRoll> lastRolls = List.of();
  private World world;
  private SupplyTicker ticker;
  private boolean prepared;

  public SupplyCoordinator(
      JavaPlugin plugin,
      String worldName,
      SupplySettings settings,
      BorderCoordinator borderCoordinator,
      GameTaskRegistry taskRegistry,
      Random random) {
    this.plugin = Objects.requireNonNull(plugin, "plugin");
    this.worldName = Objects.requireNonNull(worldName, "worldName");
    this.settings = Objects.requireNonNull(settings, "settings");
    this.borderCoordinator = Objects.requireNonNull(borderCoordinator, "borderCoordinator");
    this.taskRegistry = Objects.requireNonNull(taskRegistry, "taskRegistry");
    this.random = Objects.requireNonNull(random, "random");
    this.supplyMarker = new NamespacedKey(plugin, "supply_chest");
  }

  public void prepareGame() {
    if (prepared) {
      throw new IllegalStateException("Supply runtime is already prepared");
    }
    world = Bukkit.getWorld(worldName);
    if (world == null) {
      throw new IllegalStateException("Configured supply world is not loaded: " + worldName);
    }
    prepared = true;
  }

  public void startGame() {
    requirePrepared();
    if (!settings.enabled()) {
      return;
    }
    SupplyTicker newTicker = new SupplyTicker();
    ticker = newTicker;
    taskRegistry.register(newTicker);
    try {
      newTicker.schedule();
    } catch (RuntimeException exception) {
      newTicker.cancel();
      throw exception;
    }
  }

  public Optional<Location> spawnNow() {
    requirePrepared();
    BorderUiState border =
        borderCoordinator
            .uiState()
            .orElseThrow(() -> new IllegalStateException("Border state is unavailable"));
    BorderZone selectedZone = border.nextZone().orElse(border.currentZone());
    if (selectedZone.size() < settings.borderMargin() * 2.0) {
      plugin.getLogger().warning("Skipped a supply drop because the selected border is too small.");
      return Optional.empty();
    }
    for (int attempt = 0; attempt < settings.locationAttempts(); attempt++) {
      BorderPoint candidate =
          locationPlanner.select(selectedZone, settings.borderMargin(), random);
      Optional<Location> resolved = resolveSurface(candidate);
      if (resolved.isPresent()) {
        Location location = resolved.get();
        List<SupplyRoll> rolls = createChest(location);
        createdSupplies.add(location.clone());
        lastLocation = location.clone();
        lastRolls = rolls;
        Bukkit.broadcastMessage(
            formatAnnouncement(location.getBlockX(), location.getBlockZ()));
        return Optional.of(location.clone());
      }
    }
    plugin
        .getLogger()
        .warning(
            "Skipped a supply drop after "
                + settings.locationAttempts()
                + " unsafe location candidates.");
    return Optional.empty();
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
    for (Location location : new ArrayList<>(createdSupplies)) {
      try {
        Block block = location.getBlock();
        if (block.getState() instanceof Chest chest
            && chest
                .getPersistentDataContainer()
                .has(supplyMarker, PersistentDataType.BYTE)) {
          block.setType(Material.AIR, false);
        }
      } catch (RuntimeException exception) {
        if (failure == null) {
          failure = exception;
        } else {
          failure.addSuppressed(exception);
        }
      }
    }
    ticker = null;
    createdSupplies.clear();
    lastLocation = null;
    lastRolls = List.of();
    world = null;
    prepared = false;
    if (failure != null) {
      throw failure;
    }
  }

  public String statusSummary() {
    String last =
        lastLocation == null
            ? "none"
            : "("
                + lastLocation.getBlockX()
                + ","
                + lastLocation.getBlockY()
                + ","
                + lastLocation.getBlockZ()
                + ")";
    String loot =
        lastRolls.stream()
            .map(roll -> roll.slot() + "=" + roll.material() + "x" + roll.amount())
            .collect(java.util.stream.Collectors.joining(",", "{", "}"));
    return "supply="
        + (prepared && settings.enabled() ? "active" : "inactive")
        + ", interval="
        + settings.intervalSeconds()
        + "s, created="
        + createdSupplies.size()
        + ", last="
        + last
        + ", loot="
        + loot;
  }

  static String formatAnnouncement(int x, int z) {
    return ChatColor.RED
        + "|< 배틀로얄 >| "
        + ChatColor.WHITE
        + "< "
        + x
        + ", "
        + z
        + " >"
        + ChatColor.GRAY
        + " 에 보급이 소환되었습니다!";
  }

  private Optional<Location> resolveSurface(BorderPoint point) {
    int x = (int) Math.floor(point.x());
    int z = (int) Math.floor(point.z());
    int supportY = world.getHighestBlockYAt(x, z, HeightMap.MOTION_BLOCKING_NO_LEAVES);
    if (supportY < world.getMinHeight() || supportY + 2 >= world.getMaxHeight()) {
      return Optional.empty();
    }
    Block support = world.getBlockAt(x, supportY, z);
    Block target = world.getBlockAt(x, supportY + 1, z);
    Block head = world.getBlockAt(x, supportY + 2, z);
    if (!support.getType().isSolid()
        || support.isLiquid()
        || !target.getType().isAir()
        || !head.getType().isAir()) {
      return Optional.empty();
    }
    return Optional.of(target.getLocation());
  }

  private List<SupplyRoll> createChest(Location location) {
    Block block = location.getBlock();
    block.setType(Material.CHEST, false);
    if (!(block.getState() instanceof Chest chest)) {
      block.setType(Material.AIR, false);
      throw new IllegalStateException("Placed supply block did not become a chest");
    }
    chest.getBlockInventory().clear();
    chest
        .getPersistentDataContainer()
        .set(supplyMarker, PersistentDataType.BYTE, (byte) 1);
    List<SupplyRoll> rolls = lootGenerator.generate(settings.items(), random);
    for (SupplyRoll roll : rolls) {
      chest
          .getBlockInventory()
          .setItem(roll.slot(), new org.bukkit.inventory.ItemStack(roll.material(), roll.amount()));
    }
    chest.update(true, false);
    return rolls;
  }

  private void requirePrepared() {
    if (!prepared || world == null) {
      throw new IllegalStateException("Supply runtime is not prepared");
    }
  }

  private final class SupplyTicker implements Runnable, GameTaskRegistry.CancellableTask {

    private BukkitTask task;
    private boolean cancelled;

    void schedule() {
      long initialTicks = Math.max(1L, settings.initialDelaySeconds() * 20L);
      long intervalTicks = settings.intervalSeconds() * 20L;
      task = Bukkit.getScheduler().runTaskTimer(plugin, this, initialTicks, intervalTicks);
    }

    @Override
    public void run() {
      try {
        spawnNow();
      } catch (RuntimeException exception) {
        plugin
            .getLogger()
            .log(Level.WARNING, "Supply creation failed; the next cycle remains scheduled.", exception);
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
