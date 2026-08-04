package org.plugin.lastfrontier.downed;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.File;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

class DownedSettingsTest {

  @Test
  void loadsConfirmedValuesFromBundledConfiguration() {
    YamlConfiguration configuration =
        YamlConfiguration.loadConfiguration(new File("src/main/resources/config.yml"));

    DownedSettings settings = DownedSettings.from(configuration);

    assertEquals(60, settings.bleedoutSeconds());
    assertEquals(10, settings.bleedoutStackPenaltySeconds());
    assertEquals(10, settings.minimumBleedoutSeconds());
    assertEquals(60, settings.bleedoutSecondsForStack(1));
    assertEquals(50, settings.bleedoutSecondsForStack(2));
    assertEquals(10, settings.bleedoutSecondsForStack(6));
    assertEquals(10, settings.bleedoutSecondsForStack(100));
    assertEquals(5, settings.reviveDurationSeconds());
    assertEquals(2.0, settings.reviveRangeBlocks());
    assertEquals(0.30, settings.reviveHealthRatio());
    assertEquals(0.20, settings.movementSpeedMultiplier());
    assertEquals(2, settings.updateTicks());
  }

  @Test
  void rejectsUnsafeValues() {
    assertThrows(
        IllegalArgumentException.class,
        () -> new DownedSettings(0, 10, 10, 8, 2.0, 0.30, 0.20, 2));
    assertThrows(
        IllegalArgumentException.class,
        () -> new DownedSettings(60, -1, 10, 8, 2.0, 0.30, 0.20, 2));
    assertThrows(
        IllegalArgumentException.class,
        () -> new DownedSettings(60, 10, 61, 8, 2.0, 0.30, 0.20, 2));
    assertThrows(
        IllegalArgumentException.class,
        () -> new DownedSettings(60, 10, 10, 0, 2.0, 0.30, 0.20, 2));
    assertThrows(
        IllegalArgumentException.class,
        () -> new DownedSettings(60, 10, 10, 8, 0.25, 0.30, 0.20, 2));
    assertThrows(
        IllegalArgumentException.class,
        () -> new DownedSettings(60, 10, 10, 8, 2.0, 0.0, 0.20, 2));
    assertThrows(
        IllegalArgumentException.class,
        () -> new DownedSettings(60, 10, 10, 8, 2.0, 0.30, 0.0, 2));
  }
}
