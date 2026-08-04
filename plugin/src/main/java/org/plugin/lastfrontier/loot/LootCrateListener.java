package org.plugin.lastfrontier.loot;

import org.bukkit.block.Block;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.inventory.InventoryMoveItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.event.block.Action;

/** Routes physical chest interaction to the 54-slot loot-crate inventory. */
public final class LootCrateListener implements Listener {

  private final LootCrateCoordinator coordinator;

  public LootCrateListener(LootCrateCoordinator coordinator) {
    this.coordinator = coordinator;
  }

  @EventHandler(priority = EventPriority.MONITOR)
  public void onQuit(PlayerQuitEvent event) {
    coordinator.handleQuit(event.getPlayer());
  }

  @EventHandler(priority = EventPriority.MONITOR)
  public void onJoin(PlayerJoinEvent event) {
    coordinator.handleJoin(event.getPlayer());
  }

  @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
  public void onOpen(PlayerInteractEvent event) {
    if (event.getAction() != Action.RIGHT_CLICK_BLOCK
        || event.getHand() != EquipmentSlot.HAND
        || event.getClickedBlock() == null) {
      return;
    }
    if (coordinator.open(event.getPlayer(), event.getClickedBlock())) {
      event.setCancelled(true);
    }
  }

  @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
  public void onBreak(BlockBreakEvent event) {
    coordinator.breakCrate(event.getBlock());
  }

  @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
  public void onEntityExplosion(EntityExplodeEvent event) {
    for (Block block : event.blockList()) {
      coordinator.breakCrate(block);
    }
  }

  @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
  public void onBlockExplosion(BlockExplodeEvent event) {
    for (Block block : event.blockList()) {
      coordinator.breakCrate(block);
    }
  }

  @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
  public void onPistonExtend(BlockPistonExtendEvent event) {
    if (event.getBlocks().stream().anyMatch(coordinator::isCrate)) {
      event.setCancelled(true);
    }
  }

  @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
  public void onPistonRetract(BlockPistonRetractEvent event) {
    if (event.getBlocks().stream().anyMatch(coordinator::isCrate)) {
      event.setCancelled(true);
    }
  }

  @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
  public void onChestPlacedBesideCrate(BlockPlaceEvent event) {
    if (coordinator.wouldConnectToCrate(event.getBlockPlaced())) {
      event.setCancelled(true);
    }
  }

  @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
  public void onHopperMove(InventoryMoveItemEvent event) {
    if (coordinator.isPhysicalCrateInventory(event.getSource())
        || coordinator.isPhysicalCrateInventory(event.getDestination())) {
      event.setCancelled(true);
    }
  }
}
