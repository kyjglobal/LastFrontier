package org.plugin.lastfrontier.match;

import java.util.Optional;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.plugin.lastfrontier.game.GameManager;
import org.plugin.lastfrontier.game.GameState;
import org.plugin.lastfrontier.combat.CombatCoordinator;

/** Converts lethal participant damage into elimination and handles unexpected real deaths. */
public final class MatchListener implements Listener {

  private static final double DAMAGE_EPSILON = 1.0E-9;

  private final GameManager gameManager;
  private final MatchCoordinator matchCoordinator;
  private final CombatCoordinator combatCoordinator;

  public MatchListener(
      GameManager gameManager,
      MatchCoordinator matchCoordinator,
      CombatCoordinator combatCoordinator) {
    this.gameManager = gameManager;
    this.matchCoordinator = matchCoordinator;
    this.combatCoordinator = combatCoordinator;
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

    Optional<Player> killer =
        combatCoordinator
            .resolvePlayerAttacker(event)
            .filter(attacker -> !attacker.getUniqueId().equals(player.getUniqueId()));
    event.setCancelled(true);
    EliminationResult result = matchCoordinator.eliminate(player);
    if (result.changed()) {
      killer.ifPresent(combatCoordinator::rewardKill);
    }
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
    EliminationResult result = matchCoordinator.eliminate(player);
    Player killer = player.getKiller();
    if (result.changed()
        && killer != null
        && !killer.getUniqueId().equals(player.getUniqueId())) {
      combatCoordinator.rewardKill(killer);
    }
  }
}
