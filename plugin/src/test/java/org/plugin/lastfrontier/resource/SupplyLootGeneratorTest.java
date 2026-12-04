package org.plugin.lastfrontier.resource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Random;
import org.bukkit.Material;
import org.junit.jupiter.api.Test;

class SupplyLootGeneratorTest {

  private final SupplyLootGenerator generator = new SupplyLootGenerator();

  @Test
  void generatedAmountsAlwaysStayInsideConfiguredRanges() {
    List<SupplyLootEntry> entries =
        List.of(
            new SupplyLootEntry(0, Material.BLAZE_ROD, new AmountRange(1, 5)),
            new SupplyLootEntry(1, Material.IRON_INGOT, new AmountRange(32, 64)));
    Random random = new Random(12345L);

    for (int iteration = 0; iteration < 1_000; iteration++) {
      List<SupplyRoll> result = generator.generate(entries, random);
      assertEquals(2, result.size());
      assertTrue(result.get(0).amount() >= 1 && result.get(0).amount() <= 5);
      assertTrue(result.get(1).amount() >= 32 && result.get(1).amount() <= 64);
    }
  }

  @Test
  void zeroAmountLeavesConfiguredSlotEmpty() {
    List<SupplyRoll> result =
        generator.generate(
            List.of(
                new SupplyLootEntry(
                    1, Material.NETHERITE_INGOT, new AmountRange(0, 0))),
            new Random(1L));

    assertTrue(result.isEmpty());
  }
}
