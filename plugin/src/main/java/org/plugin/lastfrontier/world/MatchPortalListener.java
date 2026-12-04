package org.plugin.lastfrontier.world;

import java.util.Objects;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityPortalEvent;
import org.bukkit.event.player.PlayerPortalEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.event.world.PortalCreateEvent;
import org.plugin.lastfrontier.game.GameManager;

/** Prevents portal creation and cross-dimension travel involving an active match world. */
public final class MatchPortalListener implements Listener {

  private static final int BLOCKED_PORTAL_COOLDOWN_TICKS = 100;

  private final GameManager gameManager;
  private final MatchPortalPolicy policy;

  public MatchPortalListener(GameManager gameManager, String matchWorldName) {
    this.gameManager = Objects.requireNonNull(gameManager, "gameManager");
    this.policy = new MatchPortalPolicy(matchWorldName);
  }

  @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
  public void onPortalCreate(PortalCreateEvent event) {
    if (policy.blocksCreation(gameManager.getState(), event.getWorld().getName())) {
      event.setCancelled(true);
    }
  }

  @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
  public void onPlayerPortal(PlayerPortalEvent event) {
    if (!blocksTravel(event.getFrom(), event.getTo())) {
      return;
    }
    event.setCancelled(true);
    event.getPlayer().setPortalCooldown(BLOCKED_PORTAL_COOLDOWN_TICKS);
  }

  @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
  public void onEntityPortal(EntityPortalEvent event) {
    if (!blocksTravel(event.getFrom(), event.getTo())) {
      return;
    }
    event.setCancelled(true);
    Entity entity = event.getEntity();
    entity.setPortalCooldown(BLOCKED_PORTAL_COOLDOWN_TICKS);
  }

  @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
  public void onEndGateway(PlayerTeleportEvent event) {
    if (event.getCause() != PlayerTeleportEvent.TeleportCause.END_GATEWAY
        || !blocksTravel(event.getFrom(), event.getTo())) {
      return;
    }
    event.setCancelled(true);
    event.getPlayer().setPortalCooldown(BLOCKED_PORTAL_COOLDOWN_TICKS);
  }

  private boolean blocksTravel(Location from, Location to) {
    String fromWorld = from.getWorld() == null ? null : from.getWorld().getName();
    String toWorld = to == null || to.getWorld() == null ? null : to.getWorld().getName();
    return policy.blocksTravel(gameManager.getState(), fromWorld, toWorld);
  }
}
