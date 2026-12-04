package org.plugin.lastfrontier.lobby;

import java.util.Objects;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.event.entity.FoodLevelChangeEvent;
import org.plugin.lastfrontier.world.MatchWorldCoordinator;

/** Prevents lobby health and hunger loss while leaving attack events available to hit detectors. */
public final class LobbyProtectionListener implements Listener {

  private final MatchWorldCoordinator worlds;

  public LobbyProtectionListener(MatchWorldCoordinator worlds) {
    this.worlds = Objects.requireNonNull(worlds, "worlds");
  }

  @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
  public void onDamage(EntityDamageEvent event) {
    if (!(event.getEntity() instanceof Player player) || !isInLobby(player)) {
      return;
    }

    if (event instanceof EntityDamageByEntityEvent) {
      // Keep the event uncancelled so TaCZ and other listeners can still detect a valid hit.
      event.setDamage(0.0);
      return;
    }

    event.setCancelled(true);
    if (event.getCause() == DamageCause.VOID) {
      worlds.returnPlayerToLobby(player);
    }
  }

  @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
  public void onFoodLevelChange(FoodLevelChangeEvent event) {
    if (!(event.getEntity() instanceof Player player) || !isInLobby(player)) {
      return;
    }
    event.setCancelled(true);
  }

  private boolean isInLobby(Player player) {
    return player.getWorld().getName().equals(worlds.lobbyWorldName());
  }
}
