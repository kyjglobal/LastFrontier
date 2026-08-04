package org.plugin.lastfrontier.compass;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class CompassMenuOptionTest {

  @Test
  void mapsFirstTwoMenuSlotsToBorderAndSupply() {
    assertEquals(CompassMenuOption.BORDER, CompassMenuOption.fromRawSlot(0).orElseThrow());
    assertEquals(CompassMenuOption.SUPPLY, CompassMenuOption.fromRawSlot(1).orElseThrow());
    assertEquals("자기장", CompassMenuOption.BORDER.targetLabel());
    assertEquals("보급상자", CompassMenuOption.SUPPLY.targetLabel());
  }

  @Test
  void ignoresUnusedAndPlayerInventorySlots() {
    assertTrue(CompassMenuOption.fromRawSlot(2).isEmpty());
    assertTrue(CompassMenuOption.fromRawSlot(8).isEmpty());
    assertTrue(CompassMenuOption.fromRawSlot(9).isEmpty());
    assertTrue(CompassMenuOption.fromRawSlot(-999).isEmpty());
  }
}
