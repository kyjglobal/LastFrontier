package org.plugin.lastfrontier.match;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class MatchSettingsTest {

  @Test
  void acceptsSupportedDelayRange() {
    assertDoesNotThrow(() -> new MatchSettings(0));
    assertDoesNotThrow(() -> new MatchSettings(10));
    assertDoesNotThrow(() -> new MatchSettings(300));
  }

  @Test
  void rejectsDelayOutsideSupportedRange() {
    assertThrows(IllegalArgumentException.class, () -> new MatchSettings(-1));
    assertThrows(IllegalArgumentException.class, () -> new MatchSettings(301));
  }
}
