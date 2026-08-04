package org.plugin.lastfrontier.team;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.Map;
import org.junit.jupiter.api.Test;

class SpawnPointCalculatorTest {

  private static final double LEGACY_RADIUS = Math.sqrt(2.0 * 750.0 * 750.0);
  private static final double TOLERANCE = 0.000001;
  private final SpawnPointCalculator calculator = new SpawnPointCalculator();

  @Test
  void twoTeamsPreserveLegacyCornerCoordinates() {
    Map<Integer, HorizontalPoint> points =
        calculator.calculate(2, 0.0, 0.0, LEGACY_RADIUS, 45.0);

    assertEquals(750.0, points.get(1).x(), TOLERANCE);
    assertEquals(750.0, points.get(1).z(), TOLERANCE);
    assertEquals(-750.0, points.get(2).x(), TOLERANCE);
    assertEquals(-750.0, points.get(2).z(), TOLERANCE);
  }

  @Test
  void arbitraryTeamCountUsesEqualRadiusAndAngleSpacing() {
    Map<Integer, HorizontalPoint> points = calculator.calculate(8, 100.0, -50.0, 250.0, 15.0);

    assertEquals(8, points.size());
    for (HorizontalPoint point : points.values()) {
      assertEquals(250.0, Math.hypot(point.x() - 100.0, point.z() + 50.0), TOLERANCE);
    }
    double firstAngle = angle(points.get(1));
    double secondAngle = angle(points.get(2));
    assertEquals(45.0, normalize(secondAngle - firstAngle), TOLERANCE);
  }

  @Test
  void invalidTeamCountAndRadiusAreRejected() {
    assertThrows(
        IllegalArgumentException.class,
        () -> calculator.calculate(0, 0.0, 0.0, 100.0, 0.0));
    assertThrows(
        IllegalArgumentException.class,
        () -> calculator.calculate(2, 0.0, 0.0, 0.0, 0.0));
  }

  private double angle(HorizontalPoint point) {
    return Math.toDegrees(Math.atan2(point.z() + 50.0, point.x() - 100.0));
  }

  private double normalize(double angle) {
    return (angle % 360.0 + 360.0) % 360.0;
  }
}
