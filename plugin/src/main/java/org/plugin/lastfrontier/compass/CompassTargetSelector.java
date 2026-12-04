package org.plugin.lastfrontier.compass;

import java.util.Collection;
import java.util.Objects;
import java.util.Optional;
import org.bukkit.Location;

/** Selects the closest same-world target using horizontal compass distance. */
public final class CompassTargetSelector {

  public Optional<Location> nearest(Location origin, Collection<Location> candidates) {
    Objects.requireNonNull(origin, "origin");
    Objects.requireNonNull(candidates, "candidates");
    return candidates.stream()
        .filter(Objects::nonNull)
        .filter(candidate -> Objects.equals(origin.getWorld(), candidate.getWorld()))
        .min(
            java.util.Comparator.comparingDouble(
                candidate -> horizontalDistanceSquared(origin, candidate)))
        .map(Location::clone);
  }

  private double horizontalDistanceSquared(Location origin, Location candidate) {
    double deltaX = origin.getX() - candidate.getX();
    double deltaZ = origin.getZ() - candidate.getZ();
    return deltaX * deltaX + deltaZ * deltaZ;
  }
}
