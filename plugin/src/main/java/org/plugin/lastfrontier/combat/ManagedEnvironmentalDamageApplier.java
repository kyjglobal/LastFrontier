package org.plugin.lastfrontier.combat;

import org.bukkit.Bukkit;
import org.bukkit.EntityEffect;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;

/** Dispatches one modifiable Bukkit damage event, then applies its final health result. */
public final class ManagedEnvironmentalDamageApplier {

  public boolean apply(
      Player player, double damage, ManagedEnvironmentalDamageEvent.Source source) {
    if (!Double.isFinite(damage) || damage <= 0.0 || player.isDead()) {
      return false;
    }
    ManagedEnvironmentalDamageEvent event =
        new ManagedEnvironmentalDamageEvent(player, DamageCause.WORLD_BORDER, damage, source);
    Bukkit.getPluginManager().callEvent(event);
    if (event.isCancelled() || event.getFinalDamage() <= 0.0 || player.isDead()) {
      return false;
    }

    player.setLastDamageCause(event);
    double remaining = event.getFinalDamage();
    double absorption = player.getAbsorptionAmount();
    if (absorption > 0.0) {
      double absorbed = Math.min(absorption, remaining);
      player.setAbsorptionAmount(absorption - absorbed);
      remaining -= absorbed;
    }
    if (remaining > 0.0) {
      player.setHealth(Math.max(0.0, player.getHealth() - remaining));
    }
    if (!player.isDead()) {
      player.playEffect(EntityEffect.HURT);
    }
    return true;
  }
}
