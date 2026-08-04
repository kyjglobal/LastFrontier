package org.plugin.lastfrontier.resource;

import java.util.Map;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.plugin.lastfrontier.participant.Participant;
import org.plugin.lastfrontier.participant.ParticipantRegistry;
import org.plugin.lastfrontier.participant.ParticipantState;

/** Opens the kit editor, persists its contents and grants safe item copies. */
public final class StartingKitService {

  public static final String EDITOR_TITLE = "LastFrontier 시작 장비";

  private final StartingKitRepository repository;

  public StartingKitService(StartingKitRepository repository) {
    this.repository = repository;
  }

  public void openEditor(Player player) {
    EditorHolder holder = new EditorHolder();
    Inventory inventory =
        Bukkit.createInventory(holder, StartingKitRepository.INVENTORY_SIZE, EDITOR_TITLE);
    holder.bind(inventory);
    inventory.setContents(repository.load());
    player.openInventory(inventory);
  }

  public boolean isEditor(Inventory inventory) {
    return inventory.getHolder() instanceof EditorHolder;
  }

  public void saveEditor(Inventory inventory) {
    if (!isEditor(inventory)) {
      throw new IllegalArgumentException("inventory is not a starting-kit editor");
    }
    repository.save(inventory.getContents());
  }

  public void give(Player player) {
    for (ItemStack item : repository.load()) {
      if (item == null || item.getType().isAir()) {
        continue;
      }
      Map<Integer, ItemStack> overflow = player.getInventory().addItem(item.clone());
      for (ItemStack remaining : overflow.values()) {
        player.getWorld().dropItemNaturally(player.getLocation(), remaining);
      }
    }
  }

  public int giveToInitialParticipants(ParticipantRegistry participants) {
    int recipients = 0;
    for (Participant participant : participants.all()) {
      if (participant.getState() != ParticipantState.ALIVE || !participant.isConnected()) {
        continue;
      }
      Player player = Bukkit.getPlayer(participant.getUniqueId());
      if (player != null && player.isOnline()) {
        give(player);
        recipients++;
      }
    }
    return recipients;
  }

  public int itemCount() {
    return repository.countItems();
  }

  private static final class EditorHolder implements InventoryHolder {

    private Inventory inventory;

    void bind(Inventory inventory) {
      this.inventory = inventory;
    }

    @Override
    public Inventory getInventory() {
      if (inventory == null) {
        throw new IllegalStateException("Starting-kit editor inventory is not bound yet");
      }
      return inventory;
    }
  }
}
