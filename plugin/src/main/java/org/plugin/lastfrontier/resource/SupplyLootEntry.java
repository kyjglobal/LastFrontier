package org.plugin.lastfrontier.resource;

import org.bukkit.Material;

/** One configured chest slot and its inclusive random amount. */
public record SupplyLootEntry(int slot, Material material, AmountRange amount) {

  public SupplyLootEntry {
    if (slot < 0 || slot >= 27) {
      throw new IllegalArgumentException("supply item slot must be between 0 and 26");
    }
    if (material == null || !material.isItem() || material.isAir()) {
      throw new IllegalArgumentException("supply material must be a real item");
    }
    if (amount == null || amount.maximum() > material.getMaxStackSize()) {
      throw new IllegalArgumentException("supply amount exceeds the material stack size");
    }
  }
}
