package org.plugin.lastfrontier.combat;

import java.util.Optional;
import org.bukkit.entity.AreaEffectCloud;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EvokerFangs;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.TNTPrimed;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;

/** Resolves direct and common indirect Bukkit damage sources back to a player. */
public final class CombatAttackerResolver {

  public Optional<Player> resolvePlayer(EntityDamageEvent event) {
    if (!(event instanceof EntityDamageByEntityEvent byEntity)) {
      return Optional.empty();
    }
    Entity damager = byEntity.getDamager();
    if (damager instanceof Player player) {
      return Optional.of(player);
    }
    if (damager instanceof Projectile projectile
        && projectile.getShooter() instanceof Player player) {
      return Optional.of(player);
    }
    if (damager instanceof TNTPrimed tnt && tnt.getSource() instanceof Player player) {
      return Optional.of(player);
    }
    if (damager instanceof EvokerFangs fangs && fangs.getOwner() instanceof Player player) {
      return Optional.of(player);
    }
    if (damager instanceof AreaEffectCloud cloud && cloud.getSource() instanceof Player player) {
      return Optional.of(player);
    }
    return Optional.empty();
  }
}
