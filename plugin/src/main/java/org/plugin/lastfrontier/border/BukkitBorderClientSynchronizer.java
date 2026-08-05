package org.plugin.lastfrontier.border;

import org.bukkit.entity.Player;

/** Re-applies the current world's border through Bukkit when ProtocolLib is unavailable. */
final class BukkitBorderClientSynchronizer implements BorderClientSynchronizer {

  @Override
  public void synchronize(Player player, BorderClientState state) {
    player.setWorldBorder(player.getWorld().getWorldBorder());
  }

  @Override
  public String implementationName() {
    return "bukkit";
  }
}
