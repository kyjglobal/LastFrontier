package org.plugin.lastfrontier.world;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.Objects;
import java.util.Random;
import java.util.logging.Level;
import java.util.stream.Stream;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.plugin.lastfrontier.participant.ParticipantGameModePolicy;

/** Owns the permanent lobby world and the disposable, region-rotated match world. */
public final class MatchWorldCoordinator {

  private static final double WORLD_COORDINATE_LIMIT = 29_999_984.0;

  private final JavaPlugin plugin;
  private final WorldRotationSettings settings;
  private final WorldRotationStateRepository repository;
  private final SpiralRegionPlanner planner;
  private final Random random;
  private final Path worldContainer;
  private World lobbyWorld;
  private World matchWorld;
  private WorldRotationState state;
  private boolean initialized;

  public MatchWorldCoordinator(JavaPlugin plugin, WorldRotationSettings settings) {
    this(
        plugin,
        settings,
        new WorldRotationStateRepository(
            new File(plugin.getDataFolder(), "world-rotation.yml")),
        new SpiralRegionPlanner(),
        new Random());
  }

  MatchWorldCoordinator(
      JavaPlugin plugin,
      WorldRotationSettings settings,
      WorldRotationStateRepository repository,
      SpiralRegionPlanner planner,
      Random random) {
    this.plugin = Objects.requireNonNull(plugin, "plugin");
    this.settings = Objects.requireNonNull(settings, "settings");
    this.repository = Objects.requireNonNull(repository, "repository");
    this.planner = Objects.requireNonNull(planner, "planner");
    this.random = Objects.requireNonNull(random, "random");
    this.worldContainer = plugin.getServer().getWorldContainer().toPath().toAbsolutePath().normalize();
  }

  public void initialize() {
    if (initialized) {
      throw new IllegalStateException("Match world coordinator is already initialized");
    }
    Path matchFolder = worldFolder(settings.matchWorldName());
    boolean matchFolderExisted = Files.isDirectory(matchFolder);
    lobbyWorld = loadOrCreateWorld(settings.lobbyWorldName(), null);
    matchWorld = loadOrCreateWorld(settings.matchWorldName(), null);
    state = repository.load();
    if (!matchFolderExisted && state.nextRegionIndex() > 0) {
      state = new WorldRotationState(state.generation() + 1, 0);
      repository.save(state);
      plugin
          .getLogger()
          .warning("Match world folder was missing; the saved region cursor was reset.");
    }
    validateAllRegionsFitWorldLimit();
    initialized = true;
    plugin.getLogger().info("World rotation initialized. " + statusSummary());
  }

  /** Reserves a region before game mutation. Failed starts intentionally consume the region. */
  public MatchRegion prepareNextMatch() {
    requireInitialized();
    if (state.nextRegionIndex() >= settings.matchesBeforeReset()) {
      recreateMatchWorld();
    }

    MatchRegion result =
        planner.plan(state.nextRegionIndex(), settings.regionSpacing());
    state = new WorldRotationState(state.generation(), state.nextRegionIndex() + 1);
    repository.save(state);
    plugin
        .getLogger()
        .info(
            "Reserved match region "
                + (result.index() + 1)
                + '/'
                + settings.matchesBeforeReset()
                + " at ("
                + Math.round(result.centerX())
                + ", "
                + Math.round(result.centerZ())
                + ").");
    return result;
  }

  public void returnOnlinePlayersToLobby() {
    requireInitialized();
    RuntimeException failure = null;
    for (Player player : Bukkit.getOnlinePlayers()) {
      try {
        returnPlayerToLobby(player);
      } catch (RuntimeException exception) {
        if (failure == null) {
          failure = exception;
        } else {
          failure.addSuppressed(exception);
        }
      }
    }
    if (failure != null) {
      throw failure;
    }
  }

  /** Returns only players still inside the disposable match world, preserving idle lobby users. */
  public void returnMatchWorldPlayersToLobby() {
    requireInitialized();
    RuntimeException failure = null;
    for (Player player : Bukkit.getOnlinePlayers()) {
      if (!player.getWorld().getName().equals(settings.matchWorldName())) {
        continue;
      }
      try {
        returnPlayerToLobby(player);
      } catch (RuntimeException exception) {
        if (failure == null) {
          failure = exception;
        } else {
          failure.addSuppressed(exception);
        }
      }
    }
    if (failure != null) {
      throw failure;
    }
  }

  public void returnPlayerToLobby(Player player) {
    requireInitialized();
    Location spawn = lobbyWorld.getSpawnLocation().clone().add(0.5, 0.0, 0.5);
    if (player.isInsideVehicle()) {
      player.leaveVehicle();
    }
    if (!player.teleport(spawn)) {
      throw new IllegalStateException("Failed to teleport " + player.getName() + " to the lobby");
    }
    applyLobbyGameMode(player);
  }

  public void applyLobbyGameMode(Player player) {
    Objects.requireNonNull(player, "player");
    player.setGameMode(ParticipantGameModePolicy.lobbyMode());
    player.setFoodLevel(20);
    player.setSaturation(5.0F);
    player.setExhaustion(0.0F);
  }

  public Location lobbySpawn() {
    requireInitialized();
    return lobbyWorld.getSpawnLocation().clone().add(0.5, 0.0, 0.5);
  }

  public String lobbyWorldName() {
    return settings.lobbyWorldName();
  }

  public String matchWorldName() {
    return settings.matchWorldName();
  }

  public String statusSummary() {
    if (state == null) {
      return "world-rotation=uninitialized";
    }
    return "lobby="
        + settings.lobbyWorldName()
        + ", match="
        + settings.matchWorldName()
        + ", generation="
        + state.generation()
        + ", next-region="
        + (state.nextRegionIndex() + 1)
        + '/'
        + settings.matchesBeforeReset();
  }

  private void recreateMatchWorld() {
    plugin
        .getLogger()
        .info(
            "Match region limit reached; returning players to the lobby and recreating "
                + settings.matchWorldName()
                + '.');
    returnOnlinePlayersToLobby();

    World loaded = Bukkit.getWorld(settings.matchWorldName());
    if (loaded != null && !Bukkit.unloadWorld(loaded, false)) {
      throw new IllegalStateException(
          "Could not unload match world before reset: " + settings.matchWorldName());
    }
    matchWorld = null;

    Path matchFolder = worldFolder(settings.matchWorldName());
    deleteWorldFolder(matchFolder);
    matchWorld = loadOrCreateWorld(settings.matchWorldName(), random.nextLong());
    state = new WorldRotationState(state.generation() + 1, 0);
    repository.save(state);
    plugin.getLogger().info("Match world recreation completed. " + statusSummary());
  }

  private World loadOrCreateWorld(String name, Long seed) {
    World loaded = Bukkit.getWorld(name);
    if (loaded != null) {
      return loaded;
    }
    WorldCreator creator = new WorldCreator(name);
    if (seed != null) {
      creator.seed(seed);
    }
    World created = creator.createWorld();
    if (created == null) {
      throw new IllegalStateException("Failed to create or load world: " + name);
    }
    return created;
  }

  private void validateAllRegionsFitWorldLimit() {
    double halfSize = settings.regionSize() / 2.0;
    for (int index = 0; index < settings.matchesBeforeReset(); index++) {
      MatchRegion region = planner.plan(index, settings.regionSpacing());
      if (Math.abs(region.centerX()) + halfSize > WORLD_COORDINATE_LIMIT
          || Math.abs(region.centerZ()) + halfSize > WORLD_COORDINATE_LIMIT) {
        throw new IllegalArgumentException(
            "configured match regions exceed the Minecraft world coordinate limit");
      }
    }
  }

  private Path worldFolder(String worldName) {
    return WorldRotationSettings.resolveDirectWorldFolder(worldContainer, worldName);
  }

  private void deleteWorldFolder(Path target) {
    Path expected = worldFolder(settings.matchWorldName());
    Path lobby = worldFolder(settings.lobbyWorldName());
    Path normalized = target.toAbsolutePath().normalize();
    if (!normalized.equals(expected) || normalized.equals(lobby)) {
      throw new IllegalStateException("Refusing to delete an unexpected world folder: " + target);
    }
    if (!Files.exists(normalized)) {
      return;
    }

    try (Stream<Path> paths = Files.walk(normalized)) {
      for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) {
        Files.delete(path);
      }
    } catch (IOException exception) {
      plugin
          .getLogger()
          .log(Level.SEVERE, "Failed to delete match world folder " + normalized, exception);
      throw new IllegalStateException("Failed to delete match world folder: " + normalized, exception);
    }
  }

  private void requireInitialized() {
    if (!initialized || lobbyWorld == null || matchWorld == null || state == null) {
      throw new IllegalStateException("Match world coordinator is not initialized");
    }
  }
}
