package org.plugin.lastfrontier.resource;

import org.bukkit.Material;

/** Result material and amount used instead of a block's normal drop. */
public record BlockDropRule(Material material, AmountRange amount) {

  public BlockDropRule {
    if (material == null || !material.isItem() || material.isAir()) {
      throw new IllegalArgumentException("block drop material must be a real item");
    }
    if (amount == null || amount.minimum() < 1 || amount.maximum() > material.getMaxStackSize()) {
      throw new IllegalArgumentException("block drop amount must fit one non-empty item stack");
    }
  }
}
