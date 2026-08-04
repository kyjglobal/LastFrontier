package org.plugin.lastfrontier.compass;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.logging.Level;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.plugin.lastfrontier.border.BorderCoordinator;
import org.plugin.lastfrontier.border.BorderUiState;
import org.plugin.lastfrontier.border.BorderZone;
import org.plugin.lastfrontier.participant.Participant;
import org.plugin.lastfrontier.participant.ParticipantRegistry;
import org.plugin.lastfrontier.resource.SupplyCoordinator;

/** Updates player compass targets for border changes and on-demand supply tracking. */
public final class CompassCoordinator {

  private final JavaPlugin plugin;
  private final String worldName;
  private final BorderCoordinator borderCoordinator;
  private final SupplyCoordinator supplyCoordinator;
  private final ParticipantRegistry participants;
  private final CompassTargetSelector targetSelector = new CompassTargetSelector();
  private final Map<UUID, Location> originalTargets = new HashMap<>();
  private int borderUpdateCount;
  private int supplyTrackingCount;
  private boolean prepared;

  public CompassCoordinator(
      JavaPlugin plugin,
      String worldName,
      BorderCoordinator borderCoordinator,
      SupplyCoordinator supplyCoordinator,
      ParticipantRegistry participants) {
    this.plugin = Objects.requireNonNull(plugin, "plugin");
    this.worldName = Objects.requireNonNull(worldName, "worldName");
    this.borderCoordinator = Objects.requireNonNull(borderCoordinator, "borderCoordinator");
    this.supplyCoordinator = Objects.requireNonNull(supplyCoordinator, "supplyCoordinator");
    this.participants = Objects.requireNonNull(participants, "participants");
  }

  public void prepareGame() {
    if (prepared) {
      throw new IllegalStateException("Compass runtime is already prepared");
    }
    prepared = true;
    updateBorderTargets(false);
  }

  public void updateForBorderChange() {
    if (!prepared) {
      return;
    }
    updateBorderTargets(true);
  }

  public boolean trackBorder(Player player) {
    Objects.requireNonNull(player, "player");
    if (!prepared || !isGameWorld(player)) {
      return false;
    }
    try {
      updateBorderTarget(player);
      return true;
    } catch (RuntimeException exception) {
      plugin
          .getLogger()
          .log(
              Level.WARNING,
              "Failed to select the border compass target for " + player.getName() + '.',
              exception);
      return false;
    }
  }

  public Optional<Location> trackNearestSupply(Player player) {
    Objects.requireNonNull(player, "player");
    if (!prepared || !isGameWorld(player)) {
      return Optional.empty();
    }
    Optional<Location> target =
        targetSelector.nearest(player.getLocation(), supplyCoordinator.activeSupplyLocations());
    target.ifPresent(
        location -> {
          captureOriginalTarget(player);
          player.setCompassTarget(location);
          supplyTrackingCount++;
        });
    return target.map(Location::clone);
  }

  public void handleJoin(Player player) {
    if (!prepared || participants.find(player.getUniqueId()).isEmpty() || !isGameWorld(player)) {
      return;
    }
    updateBorderTarget(player);
  }

  public void resetGame() {
    for (Map.Entry<UUID, Location> entry : new HashMap<>(originalTargets).entrySet()) {
      Player player = Bukkit.getPlayer(entry.getKey());
      if (player == null || !player.isOnline()) {
        continue;
      }
      try {
        player.setCompassTarget(entry.getValue().clone());
      } catch (RuntimeException exception) {
        plugin
            .getLogger()
            .log(
                Level.WARNING,
                "Failed to restore the original compass target for " + player.getName() + '.',
                exception);
      }
    }
    originalTargets.clear();
    borderUpdateCount = 0;
    supplyTrackingCount = 0;
    prepared = false;
  }

  public String statusSummary() {
    return "compass="
        + (prepared ? "active" : "inactive")
        + ", originals="
        + originalTargets.size()
        + ", border-updates="
        + borderUpdateCount
        + ", supply-targets="
        + supplyTrackingCount;
  }

  private int updateBorderTargets(boolean countUpdate) {
    int updatedPlayers = 0;
    for (Participant participant : participants.all()) {
      Player player = Bukkit.getPlayer(participant.getUniqueId());
      if (player == null || !player.isOnline() || !isGameWorld(player)) {
        continue;
      }
      try {
        updateBorderTarget(player);
        updatedPlayers++;
      } catch (RuntimeException exception) {
        plugin
            .getLogger()
            .log(
                Level.WARNING,
                "Failed to update the compass target for " + player.getName() + '.',
                exception);
      }
    }
    if (countUpdate && updatedPlayers > 0) {
      borderUpdateCount++;
    }
    return updatedPlayers;
  }

  private void updateBorderTarget(Player player) {
    BorderUiState border =
        borderCoordinator
            .uiState()
            .orElseThrow(() -> new IllegalStateException("Border state is unavailable"));
    BorderZone targetZone = border.nextZone().orElse(border.currentZone());
    captureOriginalTarget(player);
    player.setCompassTarget(
        new Location(
            player.getWorld(),
            targetZone.center().x(),
            player.getLocation().getY(),
            targetZone.center().z()));
  }

  private void captureOriginalTarget(Player player) {
    originalTargets.computeIfAbsent(
        player.getUniqueId(), ignored -> player.getCompassTarget().clone());
  }

  private boolean isGameWorld(Player player) {
    return player.getWorld().getName().equals(worldName);
  }
}
