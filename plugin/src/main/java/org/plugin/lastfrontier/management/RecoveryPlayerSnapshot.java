package org.plugin.lastfrontier.management;

import java.util.Arrays;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.scoreboard.ScoreboardManager;

/** Serializable subset of the pre-game player state required after a server interruption. */
final class RecoveryPlayerSnapshot {

  private static final int MAX_INVENTORY_SECTION_SIZE = 100;

  private final String playerName;
  private final String worldName;
  private final double x;
  private final double y;
  private final double z;
  private final float yaw;
  private final float pitch;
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

  RecoveryPlayerSnapshot(
      String playerName,
      String worldName,
      double x,
      double y,
      double z,
      float yaw,
      float pitch,
      GameMode gameMode,
      ItemStack[] storageContents,
      ItemStack[] armorContents,
      ItemStack[] extraContents,
      int level,
      float experience,
      int totalExperience,
      double health,
      Double maximumHealthBase,
      int foodLevel,
      float saturation,
      boolean allowFlight,
      boolean flying) {
    this(
        playerName,
        worldName,
        x,
        y,
        z,
        yaw,
        pitch,
        gameMode,
        storageContents,
        armorContents,
        extraContents,
        level,
        experience,
        totalExperience,
        health,
        maximumHealthBase,
        foodLevel,
        saturation,
        0.0F,
        0,
        0,
        List.of(),
        allowFlight,
        flying);
  }

  RecoveryPlayerSnapshot(
      String playerName,
      String worldName,
      double x,
      double y,
      double z,
      float yaw,
      float pitch,
      GameMode gameMode,
      ItemStack[] storageContents,
      ItemStack[] armorContents,
      ItemStack[] extraContents,
      int level,
      float experience,
      int totalExperience,
      double health,
      Double maximumHealthBase,
      int foodLevel,
      float saturation,
      float exhaustion,
      int fireTicks,
      int heldItemSlot,
      List<PotionEffect> potionEffects,
      boolean allowFlight,
      boolean flying) {
    this.playerName = requireText(playerName, "playerName");
    this.worldName = requireText(worldName, "worldName");
    this.x = finite(x, "x");
    this.y = finite(y, "y");
    this.z = finite(z, "z");
    this.yaw = (float) finite(yaw, "yaw");
    this.pitch = (float) finite(pitch, "pitch");
    this.gameMode = Objects.requireNonNull(gameMode, "gameMode");
    this.storageContents = cloneItems(storageContents);
    this.armorContents = cloneItems(armorContents);
    this.extraContents = cloneItems(extraContents);
    if (level < 0 || totalExperience < 0) {
      throw new IllegalArgumentException("experience values must not be negative");
    }
    if (!Float.isFinite(experience) || experience < 0.0F || experience > 1.0F) {
      throw new IllegalArgumentException("experience progress must be between 0 and 1");
    }
    if (!Double.isFinite(health) || health < 0.0) {
      throw new IllegalArgumentException("health must be finite and non-negative");
    }
    if (maximumHealthBase != null
        && (!Double.isFinite(maximumHealthBase) || maximumHealthBase <= 0.0)) {
      throw new IllegalArgumentException(
          "maximumHealthBase must be finite and positive when present");
    }
    if (foodLevel < 0 || foodLevel > 20) {
      throw new IllegalArgumentException("food level must be between 0 and 20");
    }
    if (!Float.isFinite(saturation) || saturation < 0.0F) {
      throw new IllegalArgumentException("saturation must be finite and non-negative");
    }
    if (!Float.isFinite(exhaustion) || exhaustion < 0.0F) {
      throw new IllegalArgumentException("exhaustion must be finite and non-negative");
    }
    if (heldItemSlot < 0 || heldItemSlot > 8) {
      throw new IllegalArgumentException("heldItemSlot must be between 0 and 8");
    }
    this.level = level;
    this.experience = experience;
    this.totalExperience = totalExperience;
    this.health = health;
    this.maximumHealthBase = maximumHealthBase;
    this.foodLevel = foodLevel;
    this.saturation = saturation;
    this.exhaustion = exhaustion;
    this.fireTicks = fireTicks;
    this.heldItemSlot = heldItemSlot;
    this.potionEffects = List.copyOf(Objects.requireNonNull(potionEffects, "potionEffects"));
    this.allowFlight = allowFlight;
    this.flying = flying;
  }

  static RecoveryPlayerSnapshot capture(Player player) {
    Location location = player.getLocation();
    World world = location.getWorld();
    if (world == null) {
      throw new IllegalStateException("Player location has no world: " + player.getName());
    }
    AttributeInstance maximumHealthAttribute =
        player.getAttribute(Attribute.GENERIC_MAX_HEALTH);
    return new RecoveryPlayerSnapshot(
        player.getName(),
        world.getName(),
        location.getX(),
        location.getY(),
        location.getZ(),
        location.getYaw(),
        location.getPitch(),
        player.getGameMode(),
        player.getInventory().getStorageContents(),
        player.getInventory().getArmorContents(),
        player.getInventory().getExtraContents(),
        player.getLevel(),
        player.getExp(),
        player.getTotalExperience(),
        player.getHealth(),
        maximumHealthAttribute == null ? null : maximumHealthAttribute.getBaseValue(),
        player.getFoodLevel(),
        player.getSaturation(),
        player.getExhaustion(),
        player.getFireTicks(),
        player.getInventory().getHeldItemSlot(),
        new ArrayList<>(player.getActivePotionEffects()),
        player.getAllowFlight(),
        player.isFlying());
  }

  void restore(Player player, World fallbackWorld) {
    World world = Bukkit.getWorld(worldName);
    Location destination =
        world == null
            ? Objects.requireNonNull(fallbackWorld, "fallbackWorld").getSpawnLocation()
            : new Location(world, x, y, z, yaw, pitch);
    player
        .getInventory()
        .setStorageContents(
            resized(storageContents, player.getInventory().getStorageContents().length));
    player
        .getInventory()
        .setArmorContents(resized(armorContents, player.getInventory().getArmorContents().length));
    player
        .getInventory()
        .setExtraContents(resized(extraContents, player.getInventory().getExtraContents().length));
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
    player.setGameMode(gameMode);
    player.setAllowFlight(allowFlight);
    player.setFlying(allowFlight && flying);
    AttributeInstance maximumHealthAttribute =
        player.getAttribute(Attribute.GENERIC_MAX_HEALTH);
    if (maximumHealthAttribute != null && maximumHealthBase != null) {
      maximumHealthAttribute.setBaseValue(maximumHealthBase);
    }
    double maximumHealth =
        maximumHealthAttribute == null ? 20.0 : maximumHealthAttribute.getValue();
    player.setHealth(Math.max(0.0, Math.min(health, maximumHealth)));
    ScoreboardManager scoreboardManager = Bukkit.getScoreboardManager();
    if (scoreboardManager != null) {
      player.setScoreboard(scoreboardManager.getMainScoreboard());
    }
    if (!player.teleport(destination)) {
      throw new IllegalStateException("Recovery teleport failed for " + playerName);
    }
  }

  void write(ConfigurationSection section) {
    section.set("player-name", playerName);
    section.set("location.world", worldName);
    section.set("location.x", x);
    section.set("location.y", y);
    section.set("location.z", z);
    section.set("location.yaw", yaw);
    section.set("location.pitch", pitch);
    section.set("game-mode", gameMode.name());
    writeItems(section, "inventory.storage", storageContents);
    writeItems(section, "inventory.armor", armorContents);
    writeItems(section, "inventory.extra", extraContents);
    section.set("experience.level", level);
    section.set("experience.progress", experience);
    section.set("experience.total", totalExperience);
    section.set("health", health);
    section.set("maximum-health-base", maximumHealthBase);
    section.set("food.level", foodLevel);
    section.set("food.saturation", saturation);
    section.set("food.exhaustion", exhaustion);
    section.set("fire-ticks", fireTicks);
    section.set("held-item-slot", heldItemSlot);
    section.set("potion-effects", potionEffects);
    section.set("flight.allowed", allowFlight);
    section.set("flight.flying", flying);
  }

  static RecoveryPlayerSnapshot read(ConfigurationSection section) {
    try {
      return new RecoveryPlayerSnapshot(
          requiredString(section, "player-name"),
          requiredString(section, "location.world"),
          requiredNumber(section, "location.x").doubleValue(),
          requiredNumber(section, "location.y").doubleValue(),
          requiredNumber(section, "location.z").doubleValue(),
          requiredNumber(section, "location.yaw").floatValue(),
          requiredNumber(section, "location.pitch").floatValue(),
          GameMode.valueOf(requiredString(section, "game-mode")),
          readItems(section, "inventory.storage"),
          readItems(section, "inventory.armor"),
          readItems(section, "inventory.extra"),
          requiredInteger(section, "experience.level"),
          requiredNumber(section, "experience.progress").floatValue(),
          requiredInteger(section, "experience.total"),
          requiredNumber(section, "health").doubleValue(),
          optionalNumber(section, "maximum-health-base"),
          requiredInteger(section, "food.level"),
          requiredNumber(section, "food.saturation").floatValue(),
          optionalNumber(section, "food.exhaustion", 0.0).floatValue(),
          optionalInteger(section, "fire-ticks", 0),
          optionalInteger(section, "held-item-slot", 0),
          readPotionEffects(section),
          requiredBoolean(section, "flight.allowed"),
          requiredBoolean(section, "flight.flying"));
    } catch (IllegalArgumentException exception) {
      throw new IllegalStateException("Invalid player recovery snapshot", exception);
    }
  }

  private static void writeItems(
      ConfigurationSection section, String path, ItemStack[] contents) {
    section.set(path, null);
    section.set(path + ".size", contents.length);
    for (int slot = 0; slot < contents.length; slot++) {
      ItemStack item = contents[slot];
      if (item != null && !item.getType().isAir()) {
        section.set(path + ".slots." + slot, item.clone());
      }
    }
  }

  private static ItemStack[] readItems(ConfigurationSection section, String path) {
    int size = requiredInteger(section, path + ".size");
    if (size < 0 || size > MAX_INVENTORY_SECTION_SIZE) {
      throw new IllegalStateException("Invalid recovery inventory size at " + path + ": " + size);
    }
    ItemStack[] result = new ItemStack[size];
    ConfigurationSection slots = section.getConfigurationSection(path + ".slots");
    if (slots == null) {
      return result;
    }
    for (String rawSlot : slots.getKeys(false)) {
      int slot;
      try {
        slot = Integer.parseInt(rawSlot);
      } catch (NumberFormatException exception) {
        throw new IllegalStateException("Invalid recovery inventory slot: " + rawSlot, exception);
      }
      if (slot < 0 || slot >= size) {
        throw new IllegalStateException("Recovery inventory slot is outside its size: " + slot);
      }
      ItemStack item = slots.getItemStack(rawSlot);
      result[slot] = item == null ? null : item.clone();
    }
    return result;
  }

  private static ItemStack[] resized(ItemStack[] source, int targetSize) {
    ItemStack[] result = new ItemStack[targetSize];
    for (int index = 0; index < Math.min(source.length, targetSize); index++) {
      result[index] = source[index] == null ? null : source[index].clone();
    }
    return result;
  }

  private static ItemStack[] cloneItems(ItemStack[] items) {
    Objects.requireNonNull(items, "items");
    return Arrays.stream(items)
        .map(item -> item == null ? null : item.clone())
        .toArray(ItemStack[]::new);
  }

  private static String requiredString(ConfigurationSection section, String path) {
    Object value = section.get(path);
    if (!(value instanceof String text) || text.isBlank()) {
      throw new IllegalStateException("Missing recovery string: " + path);
    }
    return text;
  }

  private static Number requiredNumber(ConfigurationSection section, String path) {
    Object value = section.get(path);
    if (!(value instanceof Number number) || !Double.isFinite(number.doubleValue())) {
      throw new IllegalStateException("Missing recovery number: " + path);
    }
    return number;
  }

  private static Double optionalNumber(ConfigurationSection section, String path) {
    Object value = section.get(path);
    if (value == null) {
      return null;
    }
    if (!(value instanceof Number number) || !Double.isFinite(number.doubleValue())) {
      throw new IllegalStateException("Invalid recovery number: " + path);
    }
    return number.doubleValue();
  }

  private static Double optionalNumber(
      ConfigurationSection section, String path, double defaultValue) {
    Double value = optionalNumber(section, path);
    return value == null ? defaultValue : value;
  }

  private static int optionalInteger(ConfigurationSection section, String path, int defaultValue) {
    if (!section.contains(path)) {
      return defaultValue;
    }
    return requiredInteger(section, path);
  }

  private static List<PotionEffect> readPotionEffects(ConfigurationSection section) {
    List<?> values = section.getList("potion-effects", List.of());
    List<PotionEffect> effects = new ArrayList<>();
    for (Object value : values) {
      if (!(value instanceof PotionEffect effect)) {
        throw new IllegalStateException("Invalid potion effect in recovery snapshot");
      }
      effects.add(effect);
    }
    return effects;
  }

  private static int requiredInteger(ConfigurationSection section, String path) {
    Number number = requiredNumber(section, path);
    if (number.doubleValue() != Math.rint(number.doubleValue())) {
      throw new IllegalStateException("Recovery value must be an integer: " + path);
    }
    return number.intValue();
  }

  private static boolean requiredBoolean(ConfigurationSection section, String path) {
    Object value = section.get(path);
    if (!(value instanceof Boolean result)) {
      throw new IllegalStateException("Missing recovery boolean: " + path);
    }
    return result;
  }

  private static String requireText(String value, String name) {
    if (value == null || value.isBlank()) {
      throw new IllegalArgumentException(name + " must not be blank");
    }
    return value;
  }

  private static double finite(double value, String name) {
    if (!Double.isFinite(value)) {
      throw new IllegalArgumentException(name + " must be finite");
    }
    return value;
  }
}
