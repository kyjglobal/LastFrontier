package org.plugin.lastfrontier.border;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class BorderZoneTest {

  private final BorderZone zone = new BorderZone(new BorderPoint(100.0, -50.0), 200.0);

  @Test
  void includesCenterInteriorAndExactSquareBoundary() {
    assertTrue(zone.contains(100.0, -50.0));
    assertTrue(zone.contains(0.0, -150.0));
    assertTrue(zone.contains(200.0, 50.0));
  }

  @Test
  void rejectsCoordinatesOutsideEitherAxisAndNonFiniteValues() {
    assertFalse(zone.contains(-0.001, -50.0));
    assertFalse(zone.contains(100.0, 50.001));
    assertFalse(zone.contains(Double.NaN, -50.0));
  }

  @Test
  void measuresSquareOutsideDistanceFromTheFurthestExceededAxis() {
    assertEquals(0.0, zone.outsideDistance(100.0, -50.0));
    assertEquals(25.0, zone.outsideDistance(225.0, -50.0));
    assertEquals(40.0, zone.outsideDistance(205.0, 90.0));
  }
}
