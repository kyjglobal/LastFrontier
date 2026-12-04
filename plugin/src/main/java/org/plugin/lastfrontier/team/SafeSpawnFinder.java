package org.plugin.lastfrontier.team;

import java.util.EnumSet;
import java.util.Optional;
import java.util.Set;
import org.bukkit.HeightMap;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;

/** Finds a solid, non-hazardous surface with enough standing room around a target. */
public final class SafeSpawnFinder {

  private static final Set<Material> UNSAFE_GROUND =
      EnumSet.of(
          Material.WATER,
          Material.LAVA,
          Material.FIRE,
          Material.SOUL_FIRE,
          Material.CACTUS,
          Material.MAGMA_BLOCK,
          Material.POWDER_SNOW,
          Material.CAMPFIRE,
          Material.SOUL_CAMPFIRE);

  public Optional<Location> find(
      World world,
      HorizontalPoint target,
      int searchRadius,
      int verticalClearance) {
    int originX = (int) Math.floor(target.x());
    int originZ = (int) Math.floor(target.z());

    for (int radius = 0; radius <= searchRadius; radius++) {
      for (int xOffset = -radius; xOffset <= radius; xOffset++) {
        for (int zOffset = -radius; zOffset <= radius; zOffset++) {
          if (radius > 0 && Math.abs(xOffset) != radius && Math.abs(zOffset) != radius) {
            continue;
          }
          Optional<Location> candidate =
              inspect(world, originX + xOffset, originZ + zOffset, verticalClearance);
          if (candidate.isPresent()) {
            return candidate;
          }
        }
      }
    }
    return Optional.empty();
  }

  private Optional<Location> inspect(World world, int x, int z, int verticalClearance) {
    int groundY = world.getHighestBlockYAt(x, z, HeightMap.MOTION_BLOCKING_NO_LEAVES);
    Block ground = world.getBlockAt(x, groundY, z);
    if (ground.isPassable()
        || UNSAFE_GROUND.contains(ground.getType())
        || !ground.getType().isSolid()) {
      return Optional.empty();
    }

    for (int offset = 1; offset <= verticalClearance; offset++) {
      if (!world.getBlockAt(x, groundY + offset, z).isPassable()) {
        return Optional.empty();
      }
    }
    return Optional.of(new Location(world, x + 0.5, groundY + 1.0, z + 0.5));
  }
}
