package org.plugin.lastfrontier.compass;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.bukkit.Location;
import org.junit.jupiter.api.Test;

class CompassTargetSelectorTest {

  private final CompassTargetSelector selector = new CompassTargetSelector();

  @Test
  void selectsNearestTargetByHorizontalDistance() {
    Location origin = new Location(null, 0.0, 100.0, 0.0);
    Location horizontallyNear = new Location(null, 3.0, -50.0, 4.0);
    Location horizontallyFar = new Location(null, 9.0, 100.0, 0.0);

    Location selected =
        selector.nearest(origin, List.of(horizontallyFar, horizontallyNear)).orElseThrow();

    assertEquals(horizontallyNear, selected);
  }

  @Test
  void returnsEmptyWhenThereAreNoSupplyTargets() {
    assertTrue(selector.nearest(new Location(null, 0.0, 0.0, 0.0), List.of()).isEmpty());
  }
}
