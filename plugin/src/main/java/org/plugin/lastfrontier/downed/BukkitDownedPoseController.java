package org.plugin.lastfrontier.downed;

import org.bukkit.entity.Player;

/** Bukkit-only fallback used when packet pose support is unavailable. */
final class BukkitDownedPoseController implements DownedPoseController {

  @Override
  public void apply(Player player) {
    player.setSwimming(true);
  }

  @Override
  public void refresh(Player player) {
    player.setSwimming(true);
  }

  @Override
  public void clear(Player player) {
    player.setSwimming(false);
  }

  @Override
  public void shutdown() {}

  @Override
  public String implementationName() {
    return "bukkit-fallback";
  }
}
