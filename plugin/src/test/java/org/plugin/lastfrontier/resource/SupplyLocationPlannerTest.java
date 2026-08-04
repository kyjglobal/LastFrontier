package org.plugin.lastfrontier.resource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Random;
import org.junit.jupiter.api.Test;
import org.plugin.lastfrontier.border.BorderPoint;
import org.plugin.lastfrontier.border.BorderZone;

class SupplyLocationPlannerTest {

  private final SupplyLocationPlanner planner = new SupplyLocationPlanner();

  @Test
  void everyCandidateStaysInsideConfiguredEdgeMargin() {
    BorderZone zone = new BorderZone(new BorderPoint(200.0, -300.0), 1_000.0);
    Random random = new Random(9876L);

    for (int iteration = 0; iteration < 10_000; iteration++) {
      BorderPoint point = planner.select(zone, 10.0, random);
      assertTrue(Math.abs(point.x() - 200.0) <= 490.0);
      assertTrue(Math.abs(point.z() + 300.0) <= 490.0);
    }
  }

  @Test
  void exactHalfSizeMarginSelectsOnlyTheCenter() {
    BorderPoint point =
        planner.select(
            new BorderZone(new BorderPoint(12.0, 34.0), 20.0),
            10.0,
            new Random(1L));

    assertEquals(new BorderPoint(12.0, 34.0), point);
  }

  @Test
  void rejectsMarginLargerThanZone() {
    assertThrows(
        IllegalArgumentException.class,
        () ->
            planner.select(
                new BorderZone(new BorderPoint(0.0, 0.0), 10.0),
                6.0,
                new Random(1L)));
  }
}
