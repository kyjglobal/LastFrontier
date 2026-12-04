package org.plugin.lastfrontier.border;

import java.io.File;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

/** Creates and loads the dedicated border.yml file. */
public final class BorderConfigurationLoader {

  private BorderConfigurationLoader() {}

  public static BorderSettings load(JavaPlugin plugin) {
    File borderFile = new File(plugin.getDataFolder(), "border.yml");
    if (!borderFile.isFile()) {
      plugin.saveResource("border.yml", false);
    }
    return BorderSettings.from(YamlConfiguration.loadConfiguration(borderFile));
  }
}
