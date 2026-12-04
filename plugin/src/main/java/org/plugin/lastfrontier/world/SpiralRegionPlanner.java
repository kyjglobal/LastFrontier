package org.plugin.lastfrontier.world;

/** Places match regions on an outward square spiral so adjacent games do not overlap. */
public final class SpiralRegionPlanner {

  public MatchRegion plan(int index, int spacing) {
    if (index < 0) {
      throw new IllegalArgumentException("region index must not be negative");
    }
    if (spacing < 1) {
      throw new IllegalArgumentException("region spacing must be positive");
    }
    if (index == 0) {
      return new MatchRegion(0, 0.0, 0.0);
    }

    int x = 0;
    int z = 0;
    int visited = 0;
    int legLength = 1;
    int[][] directions = {{1, 0}, {0, 1}, {-1, 0}, {0, -1}};
    int direction = 0;

    while (visited < index) {
      for (int repeatedLeg = 0; repeatedLeg < 2; repeatedLeg++) {
        int[] delta = directions[direction % directions.length];
        for (int step = 0; step < legLength; step++) {
          x += delta[0];
          z += delta[1];
          visited++;
          if (visited == index) {
            return new MatchRegion(index, (double) x * spacing, (double) z * spacing);
          }
        }
        direction++;
      }
      legLength++;
    }

    throw new IllegalStateException("failed to plan match region " + index);
  }
}
