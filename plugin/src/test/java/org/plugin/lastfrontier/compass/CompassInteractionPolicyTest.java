package org.plugin.lastfrontier.compass;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Method;
import org.bukkit.Material;
import org.bukkit.event.EventHandler;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.junit.jupiter.api.Test;

class CompassInteractionPolicyTest {

  @Test
  void opensForMainHandCompassRightClickInAirOrOnBlock() {
    assertTrue(
        CompassInteractionPolicy.opensMenu(
            EquipmentSlot.HAND, Action.RIGHT_CLICK_AIR, Material.COMPASS));
    assertTrue(
        CompassInteractionPolicy.opensMenu(
            EquipmentSlot.HAND, Action.RIGHT_CLICK_BLOCK, Material.COMPASS));
  }

  @Test
  void ignoresOtherHandsItemsAndActions() {
    assertFalse(
        CompassInteractionPolicy.opensMenu(
            EquipmentSlot.OFF_HAND, Action.RIGHT_CLICK_AIR, Material.COMPASS));
    assertFalse(
        CompassInteractionPolicy.opensMenu(
            EquipmentSlot.HAND, Action.RIGHT_CLICK_AIR, Material.STONE));
    assertFalse(
        CompassInteractionPolicy.opensMenu(
            EquipmentSlot.HAND, Action.LEFT_CLICK_AIR, Material.COMPASS));
  }

  @Test
  void receivesInteractionsEvenWhenAnotherBridgeCancelledThem() throws NoSuchMethodException {
    Method handler =
        CompassListener.class.getDeclaredMethod("onCompassUse", PlayerInteractEvent.class);

    EventHandler annotation = handler.getAnnotation(EventHandler.class);

    assertFalse(annotation.ignoreCancelled());
  }
}
