package org.plugin.lastfrontier.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;
import org.junit.jupiter.api.Test;

class SpiralRegionPlannerTest {

  private final SpiralRegionPlanner planner = new SpiralRegionPlanner();

  @Test
  void firstNineRegionsFollowTheExpectedSquareSpiral() {
    List<MatchRegion> expected =
        List.of(
            region(0, 0, 0),
            region(1, 4000, 0),
            region(2, 4000, 4000),
            region(3, 0, 4000),
            region(4, -4000, 4000),
            region(5, -4000, 0),
            region(6, -4000, -4000),
            region(7, 0, -4000),
            region(8, 4000, -4000));

    for (int index = 0; index < expected.size(); index++) {
      assertEquals(expected.get(index), planner.plan(index, 4000));
    }
  }

  @Test
  void rejectsInvalidInputs() {
    assertThrows(IllegalArgumentException.class, () -> planner.plan(-1, 4000));
    assertThrows(IllegalArgumentException.class, () -> planner.plan(0, 0));
  }

  private MatchRegion region(int index, int x, int z) {
    return new MatchRegion(index, x, z);
  }
}
