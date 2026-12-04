package org.plugin.lastfrontier.team;

import java.util.LinkedHashMap;
import java.util.Map;

/** Places team targets evenly on a circle around the configured center. */
public final class SpawnPointCalculator {

  public Map<Integer, HorizontalPoint> calculate(
      int teamCount, double centerX, double centerZ, double radius, double angleOffsetDegrees) {
    if (teamCount <= 0) {
      throw new IllegalArgumentException("teamCount must be positive");
    }
    if (!Double.isFinite(radius) || radius <= 0.0) {
      throw new IllegalArgumentException("radius must be a finite positive number");
    }

    Map<Integer, HorizontalPoint> points = new LinkedHashMap<>();
    double angleStep = 360.0 / teamCount;
    for (int index = 0; index < teamCount; index++) {
      double radians = Math.toRadians(angleOffsetDegrees + angleStep * index);
      points.put(
          index + 1,
          new HorizontalPoint(
              centerX + Math.cos(radians) * radius,
              centerZ + Math.sin(radians) * radius));
    }
    return points;
  }
}
