package org.plugin.lastfrontier.loot;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.Test;

class LootCrateContentsTest {

  @Test
  void collectsStorageArmorExtraAndCursorInOrderWithoutAir() {
    ItemStack gun = new ItemStack(Material.CROSSBOW);
    ItemStack helmet = new ItemStack(Material.IRON_HELMET);
    ItemStack offhand = new ItemStack(Material.SHIELD);
    ItemStack cursor = new ItemStack(Material.GOLDEN_APPLE, 2);

    List<ItemStack> result =
        LootCrateContents.collect(
            new ItemStack[] {gun, null, new ItemStack(Material.AIR)},
            new ItemStack[] {helmet},
            new ItemStack[] {offhand},
            cursor);

    assertEquals(
        List.of(Material.CROSSBOW, Material.IRON_HELMET, Material.SHIELD, Material.GOLDEN_APPLE),
        result.stream().map(ItemStack::getType).toList());
    assertEquals(2, result.get(3).getAmount());
    assertNotSame(gun, result.get(0));
    assertNotSame(cursor, result.get(3));
  }

  @Test
  void acceptsExactlyFiftyFourOccupiedSlots() {
    ItemStack[] items = new ItemStack[LootCrateContents.INVENTORY_SIZE];
    for (int slot = 0; slot < items.length; slot++) {
      items[slot] = new ItemStack(Material.STONE);
    }

    assertEquals(
        LootCrateContents.INVENTORY_SIZE,
        LootCrateContents.collect(items, null, null, null).size());
  }

  @Test
  void rejectsMoreItemsThanTheGuiCanHold() {
    ItemStack[] items = new ItemStack[LootCrateContents.INVENTORY_SIZE + 1];
    for (int slot = 0; slot < items.length; slot++) {
      items[slot] = new ItemStack(Material.STONE);
    }

    assertThrows(
        IllegalStateException.class,
        () -> LootCrateContents.collect(items, null, null, null));
  }
}
