package org.plugin.lastfrontier.loot;

import java.util.Objects;
import java.util.UUID;
import org.bukkit.Location;
import org.bukkit.block.data.BlockData;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

/** One physical chest block backed by an independent 54-slot virtual inventory. */
final class LootCrate implements InventoryHolder {

  private final UUID crateId;
  private final UUID ownerId;
  private final String ownerName;
  private final Location location;
  private final BlockData replacedBlockData;
  private Inventory inventory;
  private UUID labelEntityId;

  LootCrate(
      UUID crateId,
      UUID ownerId,
      String ownerName,
      Location location,
      BlockData replacedBlockData) {
    this.crateId = Objects.requireNonNull(crateId, "crateId");
    this.ownerId = Objects.requireNonNull(ownerId, "ownerId");
    this.ownerName = Objects.requireNonNull(ownerName, "ownerName");
    this.location = Objects.requireNonNull(location, "location").clone();
    this.replacedBlockData = Objects.requireNonNull(replacedBlockData, "replacedBlockData").clone();
  }

  UUID crateId() {
    return crateId;
  }

  UUID ownerId() {
    return ownerId;
  }

  String ownerName() {
    return ownerName;
  }

  Location location() {
    return location.clone();
  }

  BlockData replacedBlockData() {
    return replacedBlockData.clone();
  }

  void bind(Inventory inventory) {
    if (this.inventory != null) {
      throw new IllegalStateException("Loot-crate inventory is already bound");
    }
    this.inventory = Objects.requireNonNull(inventory, "inventory");
  }

  void bindLabel(UUID labelEntityId) {
    if (this.labelEntityId != null) {
      throw new IllegalStateException("Loot-crate label is already bound");
    }
    this.labelEntityId = Objects.requireNonNull(labelEntityId, "labelEntityId");
  }

  UUID labelEntityId() {
    return labelEntityId;
  }

  @Override
  public Inventory getInventory() {
    if (inventory == null) {
      throw new IllegalStateException("Loot-crate inventory is not bound yet");
    }
    return inventory;
  }
}
