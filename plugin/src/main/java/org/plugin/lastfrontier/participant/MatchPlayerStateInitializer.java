package org.plugin.lastfrontier.participant;

import org.bukkit.GameMode;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.util.Vector;

/** Replaces mutable lobby state with a deterministic, empty match state after snapshots exist. */
public final class MatchPlayerStateInitializer {

  private MatchPlayerStateInitializer() {}

  public static void initialize(Player player) {
    player.closeInventory();
    player.getInventory().setStorageContents(
        new ItemStack[player.getInventory().getStorageContents().length]);
    player.getInventory().setArmorContents(
        new ItemStack[player.getInventory().getArmorContents().length]);
    player.getInventory().setExtraContents(
        new ItemStack[player.getInventory().getExtraContents().length]);
    player.setLevel(0);
    player.setExp(0.0F);
    player.setTotalExperience(0);
    player.setFoodLevel(20);
    player.setSaturation(5.0F);
    player.setExhaustion(0.0F);
    for (PotionEffect effect : player.getActivePotionEffects()) {
      player.removePotionEffect(effect.getType());
    }
    player.setFireTicks(0);
    player.setFallDistance(0.0F);
    player.setVelocity(new Vector());
    player.setAllowFlight(false);
    player.setFlying(false);
    player.setGameMode(GameMode.ADVENTURE);
    AttributeInstance maximumHealth = player.getAttribute(Attribute.GENERIC_MAX_HEALTH);
    player.setHealth(maximumHealth == null ? 20.0 : maximumHealth.getValue());
  }
}
