package org.plugin.lastfrontier.ui;

import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.plugin.lastfrontier.game.GameManager;

/** Adds and removes game UI viewers after participant connection state is synchronized. */
public final class UiListener implements Listener {

  private final GameManager gameManager;
  private final UiCoordinator uiCoordinator;

  public UiListener(GameManager gameManager, UiCoordinator uiCoordinator) {
    this.gameManager = gameManager;
    this.uiCoordinator = uiCoordinator;
  }

  @EventHandler(priority = EventPriority.MONITOR)
  public void onPlayerJoin(PlayerJoinEvent event) {
    uiCoordinator.handleJoin(event.getPlayer(), gameManager.getState().isActive());
  }

  @EventHandler(priority = EventPriority.MONITOR)
  public void onPlayerQuit(PlayerQuitEvent event) {
    uiCoordinator.handleQuit(event.getPlayer());
  }
}
