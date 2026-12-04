package org.plugin.lastfrontier.management;

import java.io.File;
import java.time.Clock;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Objects;
import java.util.UUID;
import java.util.logging.Level;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.plugin.lastfrontier.border.WorldBorderSnapshot;

/** Coordinates durable pre-game snapshots and rollback after normal or interrupted shutdown. */
public final class RecoveryCoordinator {

  private final JavaPlugin plugin;
  private final String configuredWorldName;
  private final String fallbackWorldName;
  private final RecoveryRepository repository;
  private final Clock clock;
  private RecoveryState state = RecoveryState.empty();
  private int interruptedSessionsRecovered;

  public RecoveryCoordinator(
      JavaPlugin plugin, String configuredWorldName, String fallbackWorldName) {
    this(
        plugin,
        configuredWorldName,
        fallbackWorldName,
        new RecoveryRepository(new File(plugin.getDataFolder(), "recovery.yml")),
        Clock.systemUTC());
  }

  RecoveryCoordinator(
      JavaPlugin plugin,
      String configuredWorldName,
      String fallbackWorldName,
      RecoveryRepository repository,
      Clock clock) {
    this.plugin = Objects.requireNonNull(plugin, "plugin");
    this.configuredWorldName = Objects.requireNonNull(configuredWorldName, "configuredWorldName");
    this.fallbackWorldName = Objects.requireNonNull(fallbackWorldName, "fallbackWorldName");
    this.repository = Objects.requireNonNull(repository, "repository");
    this.clock = Objects.requireNonNull(clock, "clock");
  }

  /** Loads durable state and rolls back an active marker left by an interrupted server process. */
  public void initialize() {
    try {
      state = repository.load();
      if (state.active) {
        World recoveryWorld = Bukkit.getWorld(state.worldName);
        if (recoveryWorld == null) {
          throw new IllegalStateException(
              "Recovery world is not loaded: " + state.worldName);
        }
        state.originalBorder.restore(recoveryWorld.getWorldBorder());
        int recoveredPlayers = state.activePlayers.size();
        String interruptedSession = state.sessionId;
        state.finishActiveSession();
        interruptedSessionsRecovered++;
        plugin
            .getLogger()
            .warning(
                "[LF-RECOVERY-001] Rolled back interrupted session "
                    + interruptedSession
                    + "; queued player snapshots="
                    + recoveredPlayers
                    + '.');
      }
      restoreAvailablePlayers();
      repository.save(state);
    } catch (RuntimeException exception) {
      plugin
          .getLogger()
          .log(
              Level.SEVERE,
              "[LF-RECOVERY-002] Failed to initialize recovery state from "
                  + repository.file().getAbsolutePath(),
              exception);
      throw exception;
    }
  }

  /** Writes the rollback point before any game component mutates the world or players. */
  public void beginGame(Collection<? extends Player> onlinePlayers) {
    if (state.active) {
      throw new IllegalStateException("A recovery session is already active: " + state.sessionId);
    }
    if (!restoreAvailablePlayers()) {
      throw new IllegalStateException(
          "An online player could not be restored from an earlier game; start was blocked");
    }
    World world = Bukkit.getWorld(configuredWorldName);
    if (world == null) {
      throw new IllegalStateException("Configured recovery world is not loaded: " + configuredWorldName);
    }
    state.active = true;
    state.sessionId = UUID.randomUUID().toString();
    state.startedAtEpochMillis = clock.millis();
    state.worldName = configuredWorldName;
    state.originalBorder = WorldBorderSnapshot.capture(world.getWorldBorder());
    state.activePlayers.clear();
    for (Player player : onlinePlayers) {
      state.activePlayers.put(player.getUniqueId(), RecoveryPlayerSnapshot.capture(player));
    }
    saveOrThrow("LF-RECOVERY-003", "create the pre-game recovery point");
    plugin
        .getLogger()
        .info(
            "Recovery point created: session="
                + shortSessionId()
                + ", players="
                + state.activePlayers.size()
                + ", file="
                + repository.file().getName());
  }

  /** Captures a late spectator before the active game changes their state. */
  public void captureIfActive(Player player) {
    if (!state.active || state.activePlayers.containsKey(player.getUniqueId())) {
      return;
    }
    state.activePlayers.put(player.getUniqueId(), RecoveryPlayerSnapshot.capture(player));
    try {
      repository.save(state);
    } catch (RuntimeException exception) {
      state.activePlayers.remove(player.getUniqueId());
      plugin
          .getLogger()
          .log(
              Level.SEVERE,
              "[LF-RECOVERY-004] Failed to persist late-join recovery snapshot for "
                  + player.getName(),
              exception);
      throw exception;
    }
  }

  /** Completes a graceful reset, retaining only snapshots for players who remain offline. */
  public void completeGame(boolean runtimeRestoreSucceeded) {
    if (!state.active) {
      repository.save(state);
      return;
    }
    state.finishActiveSession();
    if (runtimeRestoreSucceeded) {
      discardOnlinePendingPlayers();
    } else {
      restoreAvailablePlayers();
    }
    saveOrThrow("LF-RECOVERY-005", "complete the recovery state");
    plugin
        .getLogger()
        .info(
            "Recovery point completed; pending offline restores=" + state.pendingPlayers.size() + '.');
  }

  /** Restores an old offline snapshot before normal join processing continues. */
  public boolean restorePending(Player player) {
    RecoveryPlayerSnapshot snapshot = state.pendingPlayers.get(player.getUniqueId());
    if (snapshot == null) {
      return false;
    }
    try {
      World fallbackWorld = Bukkit.getWorld(fallbackWorldName);
      if (fallbackWorld == null) {
        throw new IllegalStateException("Recovery fallback world is not loaded: " + fallbackWorldName);
      }
      snapshot.restore(player, fallbackWorld);
      state.pendingPlayers.remove(player.getUniqueId());
      repository.save(state);
      player.sendMessage(ChatColor.GREEN + "중단되었거나 종료된 경기 이전 상태가 복구되었습니다.");
      plugin
          .getLogger()
          .info(
              "Restored pending recovery snapshot for "
                  + player.getName()
                  + " ("
                  + player.getUniqueId()
                  + ").");
      return true;
    } catch (RuntimeException exception) {
      state.pendingPlayers.put(player.getUniqueId(), snapshot);
      plugin
          .getLogger()
          .log(
              Level.SEVERE,
              "[LF-RECOVERY-006] Failed to restore pending player "
                  + player.getName()
                  + "; snapshot was retained.",
              exception);
      player.sendMessage(ChatColor.RED + "이전 경기 상태 복구에 실패했습니다. 관리자 로그를 확인해 주세요.");
      return false;
    }
  }

  public String statusSummary() {
    String mode = state.active ? "active" : state.pendingPlayers.isEmpty() ? "clean" : "pending";
    long ageSeconds =
        state.active ? Math.max(0L, (clock.millis() - state.startedAtEpochMillis) / 1_000L) : 0L;
    return "recovery="
        + mode
        + ", session="
        + shortSessionId()
        + ", age="
        + ageSeconds
        + "s, active-snapshots="
        + state.activePlayers.size()
        + ", pending="
        + state.pendingPlayers.size()
        + ", interrupted="
        + interruptedSessionsRecovered;
  }

  public int getPendingRestoreCount() {
    return state.pendingPlayers.size();
  }

  public boolean isActive() {
    return state.active;
  }

  private boolean restoreAvailablePlayers() {
    boolean succeeded = true;
    for (UUID uniqueId : new ArrayList<>(state.pendingPlayers.keySet())) {
      Player player = Bukkit.getPlayer(uniqueId);
      if (player != null && player.isOnline()) {
        succeeded &= restorePending(player);
      }
    }
    return succeeded;
  }

  private void discardOnlinePendingPlayers() {
    for (UUID uniqueId : new ArrayList<>(state.pendingPlayers.keySet())) {
      Player player = Bukkit.getPlayer(uniqueId);
      if (player != null && player.isOnline()) {
        state.pendingPlayers.remove(uniqueId);
      }
    }
  }

  private void saveOrThrow(String code, String action) {
    try {
      repository.save(state);
    } catch (RuntimeException exception) {
      plugin
          .getLogger()
          .log(
              Level.SEVERE,
              '[' + code + "] Failed to " + action + " at " + repository.file().getAbsolutePath(),
              exception);
      throw exception;
    }
  }

  private String shortSessionId() {
    if (state.sessionId == null) {
      return "none";
    }
    return state.sessionId.substring(0, Math.min(8, state.sessionId.length()));
  }
}
