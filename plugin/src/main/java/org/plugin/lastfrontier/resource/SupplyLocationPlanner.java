package org.plugin.lastfrontier.resource;

import java.util.Objects;
import java.util.Random;
import org.plugin.lastfrontier.border.BorderPoint;
import org.plugin.lastfrontier.border.BorderZone;

/** Selects horizontal supply candidates inside a square zone with an edge margin. */
public final class SupplyLocationPlanner {

  public BorderPoint select(BorderZone zone, double margin, Random random) {
    Objects.requireNonNull(zone, "zone");
    Objects.requireNonNull(random, "random");
    if (!Double.isFinite(margin) || margin < 0.0) {
      throw new IllegalArgumentException("supply border margin must be finite and non-negative");
    }
    double availableHalfSize = zone.size() / 2.0 - margin;
    if (availableHalfSize < 0.0) {
      throw new IllegalArgumentException("supply border margin is larger than the selected zone");
    }
    return new BorderPoint(
        zone.center().x() + signedOffset(availableHalfSize, random),
        zone.center().z() + signedOffset(availableHalfSize, random));
  }

  private double signedOffset(double maximum, Random random) {
    return (random.nextDouble() * 2.0 - 1.0) * maximum;
  }
}
