package org.plugin.lastfrontier.compass;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.plugin.lastfrontier.game.GameManager;
import org.plugin.lastfrontier.game.GameState;
import org.plugin.lastfrontier.message.GameAnnouncementFormatter;
import org.plugin.lastfrontier.participant.ParticipantRegistry;
import org.plugin.lastfrontier.participant.ParticipantState;

/** Handles compass supply selection and reconnect target restoration. */
public final class CompassListener implements Listener {

  private final GameManager gameManager;
  private final ParticipantRegistry participants;
  private final CompassCoordinator compassCoordinator;
  private final CompassMenu compassMenu;

  public CompassListener(
      GameManager gameManager,
      ParticipantRegistry participants,
      CompassCoordinator compassCoordinator) {
    this.gameManager = gameManager;
    this.participants = participants;
    this.compassCoordinator = compassCoordinator;
    this.compassMenu = new CompassMenu();
  }

  @EventHandler(priority = EventPriority.MONITOR)
  public void onPlayerJoin(PlayerJoinEvent event) {
    if (gameManager.getState().isActive()) {
      compassCoordinator.handleJoin(event.getPlayer());
    }
  }

  @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
  public void onCompassUse(PlayerInteractEvent event) {
    if (event.getHand() != EquipmentSlot.HAND
        || (event.getAction() != Action.RIGHT_CLICK_AIR
            && event.getAction() != Action.RIGHT_CLICK_BLOCK)) {
      return;
    }
    ItemStack item = event.getItem();
    if (item == null || item.getType() != Material.COMPASS) {
      return;
    }
    Player player = event.getPlayer();
    ParticipantState state =
        participants
            .find(player.getUniqueId())
            .map(participant -> participant.getState())
            .orElse(null);
    if (gameManager.getState() != GameState.RUNNING
        || (state != ParticipantState.ALIVE && state != ParticipantState.DOWNED)) {
      return;
    }
    event.setCancelled(true);
    compassMenu.open(player);
  }

  @EventHandler(priority = EventPriority.HIGHEST)
  public void onCompassMenuClick(InventoryClickEvent event) {
    if (!compassMenu.isMenu(event.getView().getTopInventory())) {
      return;
    }
    event.setCancelled(true);
    if (!(event.getWhoClicked() instanceof Player player) || !canSelectTarget(player)) {
      playerCloseIfPresent(event);
      return;
    }
    CompassMenuOption.fromRawSlot(event.getRawSlot())
        .ifPresent(option -> selectTarget(player, option));
  }

  @EventHandler(priority = EventPriority.HIGHEST)
  public void onCompassMenuDrag(InventoryDragEvent event) {
    if (compassMenu.isMenu(event.getView().getTopInventory())) {
      event.setCancelled(true);
    }
  }

  private void selectTarget(Player player, CompassMenuOption option) {
    boolean updated;
    if (option == CompassMenuOption.BORDER) {
      updated = compassCoordinator.trackBorder(player);
    } else {
      updated = compassCoordinator.trackNearestSupply(player).isPresent();
      if (!updated) {
        player.sendMessage(GameAnnouncementFormatter.compassSupplyUnavailable());
        return;
      }
    }
    if (updated) {
      player.closeInventory();
      player.sendMessage(GameAnnouncementFormatter.compassUpdated());
    }
  }

  private boolean canSelectTarget(Player player) {
    ParticipantState state =
        participants
            .find(player.getUniqueId())
            .map(participant -> participant.getState())
            .orElse(null);
    return gameManager.getState() == GameState.RUNNING
        && (state == ParticipantState.ALIVE || state == ParticipantState.DOWNED);
  }

  private void playerCloseIfPresent(InventoryClickEvent event) {
    if (event.getWhoClicked() instanceof Player player) {
      player.closeInventory();
    }
  }
}
