package org.plugin.lastfrontier.border;

import java.util.logging.Level;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;

/** Selects direct packet synchronization when ProtocolLib is available. */
final class BorderClientSynchronizerFactory {

  private BorderClientSynchronizerFactory() {}

  static BorderClientSynchronizer create(JavaPlugin plugin) {
    Plugin protocolLib = plugin.getServer().getPluginManager().getPlugin("ProtocolLib");
    if (protocolLib == null || !protocolLib.isEnabled()) {
      plugin
          .getLogger()
          .warning(
              "ProtocolLib is unavailable; world-border clients use the Bukkit resync fallback.");
      return new BukkitBorderClientSynchronizer();
    }
    try {
      BorderClientSynchronizer synchronizer = new ProtocolLibBorderClientSynchronizer();
      plugin.getLogger().info("World-border client synchronization is using ProtocolLib.");
      return synchronizer;
    } catch (RuntimeException | LinkageError exception) {
      plugin
          .getLogger()
          .log(
              Level.WARNING,
              "ProtocolLib border initialization failed; using the Bukkit resync fallback.",
              exception);
      return new BukkitBorderClientSynchronizer();
    }
  }
}
