package org.plugin.lastfrontier.participant;

import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.plugin.lastfrontier.border.BorderCoordinator;
import org.plugin.lastfrontier.game.GameManager;
import org.plugin.lastfrontier.management.RecoveryCoordinator;
import org.plugin.lastfrontier.team.TeamCoordinator;

/** Keeps connection changes synchronized with the active participant registry. */
public final class ParticipantListener implements Listener {

  private final GameManager gameManager;
  private final TeamCoordinator teamCoordinator;
  private final RecoveryCoordinator recoveryCoordinator;
  private final BorderCoordinator borderCoordinator;

  public ParticipantListener(
      GameManager gameManager,
      TeamCoordinator teamCoordinator,
      RecoveryCoordinator recoveryCoordinator,
      BorderCoordinator borderCoordinator) {
    this.gameManager = gameManager;
    this.teamCoordinator = teamCoordinator;
    this.recoveryCoordinator = recoveryCoordinator;
    this.borderCoordinator = borderCoordinator;
  }

  @EventHandler(priority = EventPriority.LOWEST)
  public void onPlayerJoin(PlayerJoinEvent event) {
    recoveryCoordinator.restorePending(event.getPlayer());
    if (gameManager.getState().isActive()) {
      recoveryCoordinator.captureIfActive(event.getPlayer());
    }
    teamCoordinator.handleJoin(event.getPlayer(), gameManager.getState().isActive());
    if (gameManager.getState().isActive()) {
      borderCoordinator.synchronizePlayerNextTick(event.getPlayer());
    }
  }

  @EventHandler
  public void onPlayerQuit(PlayerQuitEvent event) {
    teamCoordinator.handleQuit(event.getPlayer(), gameManager.getState().isActive());
  }
}
