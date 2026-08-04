package org.plugin.lastfrontier.loot;

import java.util.UUID;
import org.bukkit.Location;
import org.bukkit.block.Block;

/** Stable block-coordinate key that does not retain a loaded world reference. */
record LootCrateBlockKey(UUID worldId, int x, int y, int z) {

  static LootCrateBlockKey from(Block block) {
    return new LootCrateBlockKey(
        block.getWorld().getUID(), block.getX(), block.getY(), block.getZ());
  }

  static LootCrateBlockKey from(Location location) {
    if (location.getWorld() == null) {
      throw new IllegalArgumentException("Loot-crate location must have a world");
    }
    return new LootCrateBlockKey(
        location.getWorld().getUID(),
        location.getBlockX(),
        location.getBlockY(),
        location.getBlockZ());
  }
}
