package org.plugin.lastfrontier.team;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class TeamSettingsTest {

  @Test
  void documentedDefaultsAreValid() {
    assertDoesNotThrow(
        () -> new TeamSettings(2, 180, false, 0.0, 0.0, 1060.6601717798212, 45.0, 64, 2));
  }

  @Test
  void invalidRangesAreRejected() {
    assertThrows(
        IllegalArgumentException.class,
        () -> new TeamSettings(0, 180, false, 0, 0, 100, 0, 64, 2));
    assertThrows(
        IllegalArgumentException.class,
        () -> new TeamSettings(17, 180, false, 0, 0, 100, 0, 64, 2));
    assertThrows(
        IllegalArgumentException.class,
        () -> new TeamSettings(2, -1, false, 0, 0, 100, 0, 64, 2));
    assertThrows(
        IllegalArgumentException.class,
        () -> new TeamSettings(2, 180, false, 0, 0, 100, 0, 257, 2));
    assertThrows(
        IllegalArgumentException.class,
        () -> new TeamSettings(2, 180, false, 0, 0, 100, 0, 64, 1));
  }
}
