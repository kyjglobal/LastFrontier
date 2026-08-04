package org.plugin.lastfrontier.downed;

import java.util.logging.Level;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;

/** Selects packet-backed pose rendering when ProtocolLib is available. */
public final class DownedPoseControllerFactory {

  private DownedPoseControllerFactory() {}

  public static DownedPoseController create(JavaPlugin plugin) {
    Plugin protocolLib = plugin.getServer().getPluginManager().getPlugin("ProtocolLib");
    if (protocolLib == null || !protocolLib.isEnabled()) {
      plugin
          .getLogger()
          .warning(
              "ProtocolLib is unavailable; downed movement remains active but prone rendering "
                  + "uses the Bukkit fallback.");
      return new BukkitDownedPoseController();
    }
    try {
      DownedPoseController controller = new ProtocolLibDownedPoseController(plugin);
      plugin.getLogger().info("Downed prone rendering is using ProtocolLib entity metadata.");
      return controller;
    } catch (RuntimeException | LinkageError exception) {
      plugin
          .getLogger()
          .log(
              Level.WARNING,
              "ProtocolLib pose initialization failed; using the Bukkit fallback.",
              exception);
      return new BukkitDownedPoseController();
    }
  }
}
