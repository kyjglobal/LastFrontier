package org.plugin.lastfrontier.participant;

import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.plugin.lastfrontier.game.GameManager;
import org.plugin.lastfrontier.team.TeamCoordinator;

/** Keeps connection changes synchronized with the active participant registry. */
public final class ParticipantListener implements Listener {

  private final GameManager gameManager;
  private final TeamCoordinator teamCoordinator;

  public ParticipantListener(GameManager gameManager, TeamCoordinator teamCoordinator) {
    this.gameManager = gameManager;
    this.teamCoordinator = teamCoordinator;
  }

  @EventHandler
  public void onPlayerJoin(PlayerJoinEvent event) {
    teamCoordinator.handleJoin(event.getPlayer(), gameManager.getState().isActive());
  }

  @EventHandler
  public void onPlayerQuit(PlayerQuitEvent event) {
    teamCoordinator.handleQuit(event.getPlayer(), gameManager.getState().isActive());
  }
}
