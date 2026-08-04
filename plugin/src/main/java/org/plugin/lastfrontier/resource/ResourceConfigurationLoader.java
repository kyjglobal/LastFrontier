package org.plugin.lastfrontier.resource;

import java.io.File;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

/** Installs and loads the supply and block-loot configuration files. */
public final class ResourceConfigurationLoader {

  private ResourceConfigurationLoader() {}

  public static SupplySettings loadSupply(JavaPlugin plugin) {
    return SupplySettings.from(load(plugin, "supply.yml"));
  }

  public static LootSettings loadLoot(JavaPlugin plugin) {
    return LootSettings.from(load(plugin, "loot.yml"));
  }

  private static YamlConfiguration load(JavaPlugin plugin, String name) {
    File file = new File(plugin.getDataFolder(), name);
    if (!file.exists()) {
      plugin.saveResource(name, false);
    }
    return YamlConfiguration.loadConfiguration(file);
  }
}
