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
import org.plugin.lastfrontier.downed.DownedCoordinator;

/** Routes lethal participant damage through the downed system and handles unexpected real deaths. */
public final class MatchListener implements Listener {

  private static final double DAMAGE_EPSILON = 1.0E-9;

  private final GameManager gameManager;
  private final MatchCoordinator matchCoordinator;
  private final CombatCoordinator combatCoordinator;
  private final DownedCoordinator downedCoordinator;

  public MatchListener(
      GameManager gameManager,
      MatchCoordinator matchCoordinator,
      CombatCoordinator combatCoordinator,
      DownedCoordinator downedCoordinator) {
    this.gameManager = gameManager;
    this.matchCoordinator = matchCoordinator;
    this.combatCoordinator = combatCoordinator;
    this.downedCoordinator = downedCoordinator;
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
    combatCoordinator.recordParticipantDamage(event);
    event.setCancelled(true);
    downedCoordinator.handleLethalDamage(player, killer);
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
    Player killer = player.getKiller();
    if (downedCoordinator.handleUnexpectedDeath(player, killer)) {
      matchCoordinator.scheduleDeathRecovery(player, () -> downedCoordinator.handleRespawn(player));
    }
  }
}
