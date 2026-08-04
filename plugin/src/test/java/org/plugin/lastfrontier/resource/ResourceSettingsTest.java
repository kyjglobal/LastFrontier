package org.plugin.lastfrontier.resource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.StringReader;
import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

class ResourceSettingsTest {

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
    assertEquals(Material.BLAZE_ROD, settings.items().get(0).material());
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
