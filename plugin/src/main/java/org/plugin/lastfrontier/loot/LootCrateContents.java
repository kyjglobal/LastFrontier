package org.plugin.lastfrontier.loot;

import java.util.ArrayList;
import java.util.List;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

/** Collects every carried item into the fixed 54-slot loot-crate layout. */
final class LootCrateContents {

  static final int INVENTORY_SIZE = 54;

  private LootCrateContents() {}

  static List<ItemStack> collect(
      ItemStack[] storageContents,
      ItemStack[] armorContents,
      ItemStack[] extraContents,
      ItemStack cursorItem) {
    List<ItemStack> contents = new ArrayList<>();
    append(contents, storageContents);
    append(contents, armorContents);
    append(contents, extraContents);
    append(contents, cursorItem);
    if (contents.size() > INVENTORY_SIZE) {
      throw new IllegalStateException(
          "Player carried " + contents.size() + " occupied slots, exceeding loot-crate capacity");
    }
    return List.copyOf(contents);
  }

  private static void append(List<ItemStack> destination, ItemStack[] source) {
    if (source == null) {
      return;
    }
    for (ItemStack item : source) {
      append(destination, item);
    }
  }

  private static void append(List<ItemStack> destination, ItemStack item) {
    if (item != null && item.getType() != Material.AIR && item.getAmount() > 0) {
      destination.add(item.clone());
    }
  }
}
