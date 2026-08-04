package org.plugin.lastfrontier.loot;

import java.util.List;
import java.util.UUID;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/** Immutable carried-item and position snapshot used for online and disconnected eliminations. */
record LootCrateSnapshot(UUID ownerId, String ownerName, Location location, List<ItemStack> items) {

  LootCrateSnapshot {
    location = location.clone();
    items = items.stream().map(ItemStack::clone).toList();
  }

  static LootCrateSnapshot capture(Player player) {
    return new LootCrateSnapshot(
        player.getUniqueId(),
        player.getName(),
        player.getLocation(),
        LootCrateContents.collect(
            player.getInventory().getStorageContents(),
            player.getInventory().getArmorContents(),
            player.getInventory().getExtraContents(),
            player.getItemOnCursor()));
  }
}
