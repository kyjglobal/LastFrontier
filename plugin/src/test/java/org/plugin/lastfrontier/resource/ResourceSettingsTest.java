package org.plugin.lastfrontier.resource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.InputStreamReader;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

class ResourceSettingsTest {

  @Test
  void loadsBundledSupplyConfiguration() throws Exception {
    try (var stream =
        ResourceSettingsTest.class.getResourceAsStream("/supply.yml")) {
      SupplySettings settings =
          SupplySettings.from(
              YamlConfiguration.loadConfiguration(
                  new InputStreamReader(stream, StandardCharsets.UTF_8)));

      assertTrue(settings.signal().enabled());
      assertEquals(30, settings.signal().denseSeconds());
      assertEquals(180, settings.signal().durationSeconds());
      assertEquals(28.0, settings.signal().maximumHeight());
    }
  }

  @Test
  void loadsSupplyScheduleAndItems() {
    SupplySettings settings =
        SupplySettings.from(
            yaml(
                "enabled: true\n"
                    + "initial-delay-seconds: 240\n"
                    + "interval-seconds: 240\n"
                    + "location-attempts: 64\n"
                    + "border-margin: 10\n"
                    + "items:\n"
                    + "  - slot: 0\n"
                    + "    material: BLAZE_ROD\n"
                    + "    min: 1\n"
                    + "    max: 5\n"));

    assertEquals(240, settings.intervalSeconds());
    assertEquals(64, settings.locationAttempts());
    assertEquals(180, settings.signal().durationSeconds());
    assertEquals(3, settings.signal().layers().size());
    assertEquals(Material.BLAZE_ROD, settings.items().get(0).material());
  }

  @Test
  void loadsConfiguredSupplySignalAndSwitchesParticleDensity() {
    SupplySettings settings =
        SupplySettings.from(
            yaml(
                "enabled: true\n"
                    + "initial-delay-seconds: 240\n"
                    + "interval-seconds: 240\n"
                    + "location-attempts: 64\n"
                    + "border-margin: 10\n"
                    + "signal:\n"
                    + "  dense-seconds: 10\n"
                    + "  duration-seconds: 20\n"
                    + "  layers:\n"
                    + "    - {minimum-height: 0, maximum-height: 8, radius: 1, dense-particles: 12, sparse-particles: 4, red: 200, green: 10, blue: 5}\n"
                    + "items: []\n"));

    SupplySignalSettings signal = settings.signal();
    SupplySignalLayer layer = signal.layers().get(0);
    assertEquals(12, signal.particlesFor(layer, 199L));
    assertEquals(4, signal.particlesFor(layer, 200L));
    assertFalse(signal.isExpired(399L));
    assertTrue(signal.isExpired(400L));
  }

  @Test
  void rejectsInvalidSupplySignalValues() {
    String prefix =
        "enabled: true\ninitial-delay-seconds: 240\ninterval-seconds: 240\n"
            + "location-attempts: 64\nborder-margin: 10\n";
    String invalidDuration =
        prefix + "signal: {dense-seconds: 31, duration-seconds: 30}\nitems: []\n";
    String invalidColor =
        prefix
            + "signal:\n"
            + "  layers:\n"
            + "    - {minimum-height: 0, maximum-height: 8, radius: 1, dense-particles: 12, sparse-particles: 4, red: 300, green: 10, blue: 5}\n"
            + "items: []\n";

    assertThrows(IllegalArgumentException.class, () -> SupplySettings.from(yaml(invalidDuration)));
    assertThrows(IllegalArgumentException.class, () -> SupplySettings.from(yaml(invalidColor)));
  }

  @Test
  void rejectsDuplicateSupplySlotsAndUnknownMaterials() {
    String prefix =
        "enabled: true\ninitial-delay-seconds: 240\ninterval-seconds: 240\n"
            + "location-attempts: 64\nborder-margin: 10\nitems:\n";
    String duplicate =
        prefix
            + "  - {slot: 0, material: BLAZE_ROD, min: 1, max: 1}\n"
            + "  - {slot: 0, material: QUARTZ, min: 1, max: 1}\n";
    String unknown =
        prefix + "  - {slot: 0, material: NOT_A_REAL_ITEM, min: 1, max: 1}\n";

    assertThrows(IllegalArgumentException.class, () -> SupplySettings.from(yaml(duplicate)));
    assertThrows(IllegalArgumentException.class, () -> SupplySettings.from(yaml(unknown)));
  }

  @Test
  void rejectsWrongScalarTypesInsteadOfUsingFallbackValues() {
    String supply =
        "enabled: 'true'\n"
            + "initial-delay-seconds: 240\n"
            + "interval-seconds: 240\n"
            + "location-attempts: 64\n"
            + "border-margin: 10\n"
            + "items: []\n";
    String loot =
        "block-drops:\n"
            + "  IRON_ORE:\n"
            + "    material: IRON_INGOT\n"
            + "    min: one\n"
            + "    max: 5\n";

    assertThrows(IllegalArgumentException.class, () -> SupplySettings.from(yaml(supply)));
    assertThrows(IllegalArgumentException.class, () -> LootSettings.from(yaml(loot)));
  }

  @Test
  void loadsBlockDropRulesAndRejectsUnknownBlocks() {
    LootSettings settings =
        LootSettings.from(
            yaml(
                "block-drops:\n"
                    + "  IRON_ORE:\n"
                    + "    material: IRON_INGOT\n"
                    + "    min: 1\n"
                    + "    max: 5\n"));

    BlockDropRule rule = settings.find(Material.IRON_ORE).orElseThrow();
    assertEquals(Material.IRON_INGOT, rule.material());
    assertEquals(new AmountRange(1, 5), rule.amount());
    assertThrows(
        IllegalArgumentException.class,
        () ->
            LootSettings.from(
                yaml(
                    "block-drops:\n"
                        + "  NOT_A_REAL_BLOCK:\n"
                        + "    material: STONE\n"
                        + "    min: 1\n"
                        + "    max: 1\n")));
  }

  private YamlConfiguration yaml(String content) {
    return YamlConfiguration.loadConfiguration(new StringReader(content));
  }
}
