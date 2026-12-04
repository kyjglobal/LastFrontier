package org.plugin.lastfrontier.compass;

import org.bukkit.Material;
import org.bukkit.event.block.Action;
import org.bukkit.inventory.EquipmentSlot;

/** Defines which player interaction opens the compass target menu. */
final class CompassInteractionPolicy {

  private CompassInteractionPolicy() {}

  static boolean opensMenu(EquipmentSlot hand, Action action, Material itemType) {
    return hand == EquipmentSlot.HAND
        && itemType == Material.COMPASS
        && (action == Action.RIGHT_CLICK_AIR || action == Action.RIGHT_CLICK_BLOCK);
  }
}
