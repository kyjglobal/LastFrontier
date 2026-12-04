package org.plugin.lastfrontier.loot;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.Chest;
import org.bukkit.block.Container;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

/** Creates, opens, destroys, and removes per-player loot crates for one match. */
public final class LootCrateCoordinator {

  private static final int SEARCH_RADIUS = 3;

  private final JavaPlugin plugin;
  private final NamespacedKey crateIdKey;
  private final Map<LootCrateBlockKey, LootCrate> cratesByBlock = new LinkedHashMap<>();
  private final Map<UUID, LootCrateSnapshot> disconnectedSnapshots = new LinkedHashMap<>();
  private final Set<UUID> inventoriesPendingClear = ConcurrentHashMap.newKeySet();
  private boolean prepared;

  public LootCrateCoordinator(JavaPlugin plugin) {
    this.plugin = Objects.requireNonNull(plugin, "plugin");
    this.crateIdKey = new NamespacedKey(plugin, "loot-crate-id");
  }

  public void prepareGame() {
    if (prepared) {
      throw new IllegalStateException("Loot-crate runtime is already prepared");
    }
    cratesByBlock.clear();
    disconnectedSnapshots.clear();
    inventoriesPendingClear.clear();
    prepared = true;
  }

  public void resetGame() {
    for (LootCrate crate : new ArrayList<>(cratesByBlock.values())) {
      removeAtGameEnd(crate);
    }
    cratesByBlock.clear();
    disconnectedSnapshots.clear();
    inventoriesPendingClear.clear();
    prepared = false;
  }

  public void handleQuit(Player player) {
    if (!prepared) {
      return;
    }
    try {
      disconnectedSnapshots.put(player.getUniqueId(), LootCrateSnapshot.capture(player));
    } catch (RuntimeException exception) {
      plugin
          .getLogger()
          .log(Level.WARNING, "Failed to cache carried items for " + player.getName() + '.', exception);
    }
  }

  public void handleJoin(Player player) {
    if (!prepared || !inventoriesPendingClear.remove(player.getUniqueId())) {
      return;
    }
    clearCarriedItems(player);
  }

  /** Called exactly once for each participant whose match state changed to ELIMINATED. */
  public void handleElimination(UUID playerId) {
    if (!prepared) {
      return;
    }
    Player player = Bukkit.getPlayer(playerId);
    LootCrateSnapshot snapshot;
    try {
      snapshot =
          player != null && player.isOnline()
              ? LootCrateSnapshot.capture(player)
              : disconnectedSnapshots.get(playerId);
    } catch (RuntimeException exception) {
      plugin
          .getLogger()
          .log(Level.SEVERE, "Failed to capture loot for eliminated player " + playerId + '.', exception);
      return;
    }
    if (snapshot == null) {
      plugin
          .getLogger()
          .warning("No carried-item snapshot was available for eliminated player " + playerId + '.');
      return;
    }

    try {
      createCrate(snapshot);
      disconnectedSnapshots.remove(playerId);
      if (player != null && player.isOnline()) {
        clearCarriedItems(player);
      } else {
        inventoriesPendingClear.add(playerId);
      }
    } catch (RuntimeException exception) {
      plugin
          .getLogger()
          .log(
              Level.SEVERE,
              "Failed to create a loot crate for " + snapshot.ownerName()
                  + "; their inventory was kept to prevent item loss.",
              exception);
    }
  }

  public boolean open(Player player, Block block) {
    LootCrate crate = cratesByBlock.get(LootCrateBlockKey.from(block));
    if (crate == null || !isMarkedCrate(block, crate)) {
      return false;
    }
    player.openInventory(crate.getInventory());
    return true;
  }

  public boolean isCrate(Block block) {
    return cratesByBlock.containsKey(LootCrateBlockKey.from(block));
  }

  public boolean wouldConnectToCrate(Block placedBlock) {
    if (placedBlock.getType() != Material.CHEST
        && placedBlock.getType() != Material.TRAPPED_CHEST) {
      return false;
    }
    return horizontalNeighbors(placedBlock).stream().anyMatch(this::isCrate);
  }

  public boolean isPhysicalCrateInventory(Inventory inventory) {
    Location location = inventory.getLocation();
    return location != null && cratesByBlock.containsKey(LootCrateBlockKey.from(location));
  }

  public boolean breakCrate(Block block) {
    LootCrate crate = cratesByBlock.remove(LootCrateBlockKey.from(block));
    if (crate == null) {
      return false;
    }
    removeLabel(crate);
    closeViewers(crate);
    dropContents(crate);
    return true;
  }

  public int crateCount() {
    return cratesByBlock.size();
  }

  private void createCrate(LootCrateSnapshot snapshot) {
    Block target =
        resolvePlacement(snapshot.location())
            .orElseThrow(
                () ->
                    new IllegalStateException(
                        "No free chest position near " + formatLocation(snapshot.location())));
    BlockData replacedBlockData = target.getBlockData().clone();
    UUID crateId = UUID.randomUUID();
    LootCrate crate =
        new LootCrate(
            crateId,
            snapshot.ownerId(),
            snapshot.ownerName(),
            target.getLocation(),
            replacedBlockData);
    String displayName = LootCrateNames.itemLabel(snapshot.ownerName());

    try {
      target.setType(Material.CHEST, false);
      if (!(target.getState() instanceof Chest chest)) {
        throw new IllegalStateException("Placed loot-crate block did not become a chest");
      }
      chest.getSnapshotInventory().clear();
      chest.setCustomName(ChatColor.DARK_RED + displayName);
      chest
          .getPersistentDataContainer()
          .set(crateIdKey, PersistentDataType.STRING, crateId.toString());
      if (!chest.update(true, false)) {
        throw new IllegalStateException("Failed to persist loot-crate marker");
      }

      Inventory inventory =
          Bukkit.createInventory(
              crate, LootCrateContents.INVENTORY_SIZE, ChatColor.DARK_RED + displayName);
      crate.bind(inventory);
      for (int slot = 0; slot < snapshot.items().size(); slot++) {
        inventory.setItem(slot, snapshot.items().get(slot).clone());
      }
      TextDisplay label = createLabel(target.getLocation(), displayName);
      crate.bindLabel(label.getUniqueId());
      cratesByBlock.put(LootCrateBlockKey.from(target), crate);
      plugin
          .getLogger()
          .info(
              "Created a 54-slot loot crate for "
                  + snapshot.ownerName()
                  + " at "
                  + formatLocation(target.getLocation())
                  + " with "
                  + snapshot.items().size()
                  + " occupied slots.");
    } catch (RuntimeException exception) {
      removeLabel(crate);
      target.setBlockData(replacedBlockData, false);
      throw exception;
    }
  }

  private Optional<Block> resolvePlacement(Location deathLocation) {
    World world = deathLocation.getWorld();
    if (world == null) {
      return Optional.empty();
    }
    int originX = deathLocation.getBlockX();
    int originY = deathLocation.getBlockY();
    int originZ = deathLocation.getBlockZ();

    Block exact = world.getBlockAt(originX, originY, originZ);
    if (canPlaceAt(exact)) {
      return Optional.of(exact);
    }
    for (int radius = 1; radius <= SEARCH_RADIUS; radius++) {
      for (int x = -radius; x <= radius; x++) {
        for (int z = -radius; z <= radius; z++) {
          if (Math.max(Math.abs(x), Math.abs(z)) != radius) {
            continue;
          }
          Block sameLevel = world.getBlockAt(originX + x, originY, originZ + z);
          if (canPlaceAt(sameLevel)) {
            return Optional.of(sameLevel);
          }
        }
      }
    }
    Block above = world.getBlockAt(originX, Math.min(world.getMaxHeight() - 1, originY + 1), originZ);
    return canPlaceAt(above) ? Optional.of(above) : Optional.empty();
  }

  private boolean canPlaceAt(Block block) {
    if (cratesByBlock.containsKey(LootCrateBlockKey.from(block))
        || block.getState() instanceof Container) {
      return false;
    }
    return (block.isEmpty() || block.isLiquid() || !block.getType().isSolid())
        && horizontalNeighbors(block).stream()
            .noneMatch(
                neighbor ->
                    neighbor.getType() == Material.CHEST
                        || neighbor.getType() == Material.TRAPPED_CHEST);
  }

  private List<Block> horizontalNeighbors(Block block) {
    return List.of(
        block.getRelative(1, 0, 0),
        block.getRelative(-1, 0, 0),
        block.getRelative(0, 0, 1),
        block.getRelative(0, 0, -1));
  }

  private boolean isMarkedCrate(Block block, LootCrate crate) {
    if (!(block.getState() instanceof Chest chest)) {
      return false;
    }
    String storedId =
        chest.getPersistentDataContainer().get(crateIdKey, PersistentDataType.STRING);
    return crate.crateId().toString().equals(storedId);
  }

  private void removeAtGameEnd(LootCrate crate) {
    removeLabel(crate);
    closeViewers(crate);
    crate.getInventory().clear();
    Block block = crate.location().getBlock();
    if (isMarkedCrate(block, crate)) {
      block.setBlockData(crate.replacedBlockData(), false);
    }
  }

  private TextDisplay createLabel(Location chestLocation, String displayName) {
    World world = chestLocation.getWorld();
    if (world == null) {
      throw new IllegalStateException("Loot-crate label location has no world");
    }
    Location labelLocation = chestLocation.clone().add(0.5, 1.35, 0.5);
    return world.spawn(
        labelLocation,
        TextDisplay.class,
        label -> {
          label.setText(ChatColor.WHITE + displayName);
          label.setBillboard(Display.Billboard.CENTER);
          label.setShadowed(true);
          label.setSeeThrough(true);
          label.setDefaultBackground(false);
          label.setViewRange(20.0F);
          label.setGravity(false);
          label.setInvulnerable(true);
          label.setPersistent(false);
        });
  }

  private void removeLabel(LootCrate crate) {
    UUID labelEntityId = crate.labelEntityId();
    if (labelEntityId == null) {
      return;
    }
    Entity label = Bukkit.getEntity(labelEntityId);
    if (label != null) {
      label.remove();
    }
  }

  private void closeViewers(LootCrate crate) {
    for (HumanEntity viewer : new ArrayList<>(crate.getInventory().getViewers())) {
      viewer.closeInventory();
    }
  }

  private void dropContents(LootCrate crate) {
    Location dropLocation = crate.location().add(0.5, 0.5, 0.5);
    World world = dropLocation.getWorld();
    if (world == null) {
      crate.getInventory().clear();
      return;
    }
    for (ItemStack item : crate.getInventory().getContents()) {
      if (item != null && item.getType() != Material.AIR && item.getAmount() > 0) {
        world.dropItemNaturally(dropLocation, item.clone());
      }
    }
    crate.getInventory().clear();
  }

  private void clearCarriedItems(Player player) {
    player.closeInventory();
    player.getInventory().clear();
    player.setItemOnCursor(new ItemStack(Material.AIR));
    player.updateInventory();
  }

  private String formatLocation(Location location) {
    String worldName = location.getWorld() == null ? "unknown" : location.getWorld().getName();
    return worldName
        + " ("
        + location.getBlockX()
        + ", "
        + location.getBlockY()
        + ", "
        + location.getBlockZ()
        + ')';
  }
}
