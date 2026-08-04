package org.plugin.lastfrontier.match;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.plugin.lastfrontier.game.GameManager;
import org.plugin.lastfrontier.game.GameState;

/** Converts lethal participant damage into elimination and handles unexpected real deaths. */
public final class MatchListener implements Listener {

  private static final double DAMAGE_EPSILON = 1.0E-9;

  private final GameManager gameManager;
  private final MatchCoordinator matchCoordinator;

  public MatchListener(GameManager gameManager, MatchCoordinator matchCoordinator) {
    this.gameManager = gameManager;
    this.matchCoordinator = matchCoordinator;
  }

  @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
  public void onLethalDamage(EntityDamageEvent event) {
    if (!(event.getEntity() instanceof Player player)
        || gameManager.getState() != GameState.RUNNING
        || !matchCoordinator.canEliminate(player.getUniqueId())) {
      return;
    }

    double remainingHealth = player.getHealth() + player.getAbsorptionAmount();
    if (event.getFinalDamage() + DAMAGE_EPSILON < remainingHealth) {
      return;
    }

    event.setCancelled(true);
    matchCoordinator.eliminate(player);
  }

  @EventHandler(priority = EventPriority.HIGHEST)
  public void onUnexpectedDeath(PlayerDeathEvent event) {
    Player player = event.getEntity();
    if (gameManager.getState() != GameState.RUNNING
        || !matchCoordinator.canEliminate(player.getUniqueId())) {
      return;
    }

    event.setKeepInventory(true);
    event.setKeepLevel(true);
    event.setDroppedExp(0);
    event.getDrops().clear();
    matchCoordinator.scheduleDeathRecovery(player);
    matchCoordinator.eliminate(player);
  }
}
