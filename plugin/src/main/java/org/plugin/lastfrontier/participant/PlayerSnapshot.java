package org.plugin.lastfrontier.participant;

import java.util.Arrays;
import java.util.List;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.scoreboard.Scoreboard;

/** Captures the mutable player state that the game changes and restores it after the game. */
public final class PlayerSnapshot {

  private final Location location;
  private final GameMode gameMode;
  private final ItemStack[] storageContents;
  private final ItemStack[] armorContents;
  private final ItemStack[] extraContents;
  private final int level;
  private final float experience;
  private final int totalExperience;
  private final double health;
  private final Double maximumHealthBase;
  private final int foodLevel;
  private final float saturation;
  private final float exhaustion;
  private final int fireTicks;
  private final int heldItemSlot;
  private final List<PotionEffect> potionEffects;
  private final boolean allowFlight;
  private final boolean flying;
  private final Scoreboard scoreboard;

  private PlayerSnapshot(Player player) {
    location = player.getLocation().clone();
    gameMode = player.getGameMode();
    storageContents = cloneItems(player.getInventory().getStorageContents());
    armorContents = cloneItems(player.getInventory().getArmorContents());
    extraContents = cloneItems(player.getInventory().getExtraContents());
    level = player.getLevel();
    experience = player.getExp();
    totalExperience = player.getTotalExperience();
    health = player.getHealth();
    AttributeInstance maximumHealthAttribute =
        player.getAttribute(Attribute.GENERIC_MAX_HEALTH);
    maximumHealthBase =
        maximumHealthAttribute == null ? null : maximumHealthAttribute.getBaseValue();
    foodLevel = player.getFoodLevel();
    saturation = player.getSaturation();
    exhaustion = player.getExhaustion();
    fireTicks = player.getFireTicks();
    heldItemSlot = player.getInventory().getHeldItemSlot();
    potionEffects = List.copyOf(player.getActivePotionEffects());
    allowFlight = player.getAllowFlight();
    flying = player.isFlying();
    scoreboard = player.getScoreboard();
  }

  public static PlayerSnapshot capture(Player player) {
    return new PlayerSnapshot(player);
  }

  public void restore(Player player) {
    player.getInventory().setStorageContents(cloneItems(storageContents));
    player.getInventory().setArmorContents(cloneItems(armorContents));
    player.getInventory().setExtraContents(cloneItems(extraContents));
    player.setLevel(level);
    player.setExp(experience);
    player.setTotalExperience(totalExperience);
    player.setFoodLevel(foodLevel);
    player.setSaturation(saturation);
    player.setExhaustion(exhaustion);
    player.setFireTicks(fireTicks);
    player.getInventory().setHeldItemSlot(heldItemSlot);
    for (PotionEffect effect : player.getActivePotionEffects()) {
      player.removePotionEffect(effect.getType());
    }
    for (PotionEffect effect : potionEffects) {
      player.addPotionEffect(effect, true);
    }
    player.setAllowFlight(allowFlight);
    player.setFlying(allowFlight && flying);
    player.setGameMode(gameMode);
    AttributeInstance maximumHealthAttribute =
        player.getAttribute(Attribute.GENERIC_MAX_HEALTH);
    if (maximumHealthAttribute != null && maximumHealthBase != null) {
      maximumHealthAttribute.setBaseValue(maximumHealthBase);
    }
    double maximumHealth =
        maximumHealthAttribute == null ? 20.0 : maximumHealthAttribute.getValue();
    player.setHealth(Math.min(health, maximumHealth));
    player.setScoreboard(scoreboard);
    player.teleport(location);
  }

  private static ItemStack[] cloneItems(ItemStack[] items) {
    return Arrays.stream(items)
        .map(item -> item == null ? null : item.clone())
        .toArray(ItemStack[]::new);
  }
}
