package org.plugin.lastfrontier.loot;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class LootCrateNamesTest {

  @Test
  void formatsPlayerItemLabel() {
    assertEquals("PlayerOne의 아이템", LootCrateNames.itemLabel("PlayerOne"));
  }

  @Test
  void rejectsBlankPlayerName() {
    assertThrows(IllegalArgumentException.class, () -> LootCrateNames.itemLabel("  "));
  }
}
