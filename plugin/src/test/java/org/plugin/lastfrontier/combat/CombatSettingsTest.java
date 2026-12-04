package org.plugin.lastfrontier.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.File;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

class CombatSettingsTest {

  @Test
  void loadsBundledCombatBalanceValues() {
    YamlConfiguration configuration =
        YamlConfiguration.loadConfiguration(new File("src/main/resources/config.yml"));

    CombatSettings settings = CombatSettings.from(configuration);

    assertEquals(0.5, settings.nonPlayerDamageMultiplier());
    assertEquals(2.0, settings.maximumHealthMultiplier());
    assertEquals(1, settings.gunpowderMinimum());
    assertEquals(3, settings.gunpowderMaximum());
    assertEquals(0.35, settings.amethystShardChance());
  }

  @Test
  void rejectsInvalidMultipliersRangesAndChances() {
    assertThrows(
        IllegalArgumentException.class,
        () -> new CombatSettings(1.1, 2.0, 1, 3, 0.35));
    assertThrows(
        IllegalArgumentException.class,
        () -> new CombatSettings(0.5, 0.0, 1, 3, 0.35));
    assertThrows(
        IllegalArgumentException.class,
        () -> new CombatSettings(0.5, 2.0, 3, 1, 0.35));
    assertThrows(
        IllegalArgumentException.class,
        () -> new CombatSettings(0.5, 2.0, 1, 3, 1.01));
  }
}
