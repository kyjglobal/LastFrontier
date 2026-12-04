package org.plugin.lastfrontier.ui;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class UiSettingsTest {

  @Test
  void usesFiveSecondDangerWarningIntervalByDefault() {
    assertEquals(100, UiSettings.DEFAULT_BORDER_DANGER_WARNING_INTERVAL_TICKS);
  }

  @Test
  void acceptsSupportedRefreshRange() {
    assertDoesNotThrow(() -> new UiSettings(1, true, true, true, 40));
    assertDoesNotThrow(() -> new UiSettings(10, true, true, true, 40));
    assertDoesNotThrow(() -> new UiSettings(100, true, true, true, 100));
  }

  @Test
  void rejectsRefreshOutsideSupportedRange() {
    assertThrows(IllegalArgumentException.class, () -> new UiSettings(0, true, true, true, 40));
    assertThrows(
        IllegalArgumentException.class, () -> new UiSettings(101, true, true, true, 101));
  }

  @Test
  void validatesDangerWarningInterval() {
    assertThrows(
        IllegalArgumentException.class, () -> new UiSettings(10, true, true, true, 9));
    assertThrows(
        IllegalArgumentException.class, () -> new UiSettings(10, true, true, true, 1_201));
  }

  @Test
  void reportsWhetherAnyVisualLayerIsEnabled() {
    assertTrue(new UiSettings(10, true, false, false, 40).anyEnabled());
    assertFalse(new UiSettings(10, false, false, true, 40).anyEnabled());
  }
}
