package org.plugin.lastfrontier.management;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class ManagementSettingsTest {

  @Test
  void acceptsProductionAndHeadlessTestLimits() {
    assertDoesNotThrow(() -> new ManagementSettings(2, 100, false));
    assertDoesNotThrow(() -> new ManagementSettings(0, 1, true));
  }

  @Test
  void rejectsInvalidOrReversedParticipantLimits() {
    assertThrows(IllegalArgumentException.class, () -> new ManagementSettings(-1, 10, false));
    assertThrows(IllegalArgumentException.class, () -> new ManagementSettings(2, 101, false));
    assertThrows(IllegalArgumentException.class, () -> new ManagementSettings(10, 9, false));
  }
}
