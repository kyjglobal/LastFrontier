package org.plugin.lastfrontier.combat;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.plugin.lastfrontier.game.GameManager;
import org.plugin.lastfrontier.game.GameState;

/** Applies combat balance before match lethal-damage resolution. */
public final class CombatListener implements Listener {

  private final GameManager gameManager;
  private final CombatCoordinator combatCoordinator;

  public CombatListener(GameManager gameManager, CombatCoordinator combatCoordinator) {
    this.gameManager = gameManager;
    this.combatCoordinator = combatCoordinator;
  }

  @EventHandler(priority = EventPriority.MONITOR)
  public void onPlayerJoin(PlayerJoinEvent event) {
    if (gameManager.getState().isActive()) {
      combatCoordinator.handleJoin(event.getPlayer());
    }
  }

  @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
  public void onParticipantDamage(EntityDamageEvent event) {
    if (gameManager.getState() == GameState.RUNNING) {
      combatCoordinator.reduceNonPlayerDamage(event);
    }
  }

  @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
  public void onParticipantDamageRecorded(EntityDamageEvent event) {
    if (gameManager.getState() == GameState.RUNNING) {
      combatCoordinator.recordParticipantDamage(event);
    }
  }

  @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
  public void onNonPlayerDeath(EntityDeathEvent event) {
    if (gameManager.getState() != GameState.RUNNING || event.getEntity() instanceof Player) {
      return;
    }
    Player killer = event.getEntity().getKiller();
    if (killer != null) {
      combatCoordinator.rewardKill(killer);
    }
  }
}
