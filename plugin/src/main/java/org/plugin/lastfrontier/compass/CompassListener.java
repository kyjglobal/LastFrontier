package org.plugin.lastfrontier.compass;

import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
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

  public CompassListener(
      GameManager gameManager,
      ParticipantRegistry participants,
      CompassCoordinator compassCoordinator) {
    this.gameManager = gameManager;
    this.participants = participants;
    this.compassCoordinator = compassCoordinator;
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
    compassCoordinator
        .trackNearestSupply(player)
        .ifPresentOrElse(
            location ->
                player.sendMessage(
                    GameAnnouncementFormatter.compassTrackingSupply(
                        location.getBlockX(), location.getBlockZ())),
            () -> player.sendMessage(GameAnnouncementFormatter.compassSupplyUnavailable()));
  }
}
