package org.plugin.lastfrontier.resource;

import java.io.File;
import java.io.IOException;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

/** Persists all 54 starting-kit slots using Bukkit ItemStack serialization. */
public final class StartingKitRepository {

  public static final int INVENTORY_SIZE = 54;

  private final File file;

  public StartingKitRepository(JavaPlugin plugin) {
    this(new File(plugin.getDataFolder(), "starting-kit.yml"));
  }

  StartingKitRepository(File file) {
    this.file = file;
  }

  public ItemStack[] load() {
    ItemStack[] contents = new ItemStack[INVENTORY_SIZE];
    if (!file.exists()) {
      return contents;
    }
    YamlConfiguration configuration = YamlConfiguration.loadConfiguration(file);
    ConfigurationSection section = configuration.getConfigurationSection("items");
    if (section == null) {
      return contents;
    }
    for (String rawSlot : section.getKeys(false)) {
      int slot;
      try {
        slot = Integer.parseInt(rawSlot);
      } catch (NumberFormatException exception) {
        throw new IllegalStateException("Invalid starting-kit slot: " + rawSlot, exception);
      }
      if (slot < 0 || slot >= INVENTORY_SIZE) {
        throw new IllegalStateException("Starting-kit slot is outside 0-53: " + slot);
      }
      ItemStack item = section.getItemStack(rawSlot);
      contents[slot] = item == null ? null : item.clone();
    }
    return contents;
  }

  public void save(ItemStack[] contents) {
    if (contents.length != INVENTORY_SIZE) {
      throw new IllegalArgumentException("starting-kit inventory must contain exactly 54 slots");
    }
    YamlConfiguration configuration = new YamlConfiguration();
    for (int slot = 0; slot < contents.length; slot++) {
      ItemStack item = contents[slot];
      if (item != null && !item.getType().isAir()) {
        configuration.set("items." + slot, item.clone());
      }
    }
    try {
      configuration.save(file);
    } catch (IOException exception) {
      throw new IllegalStateException("Failed to save starting-kit.yml", exception);
    }
  }

  public int countItems() {
    int count = 0;
    for (ItemStack item : load()) {
      if (item != null && !item.getType().isAir()) {
        count++;
      }
    }
    return count;
  }
}
