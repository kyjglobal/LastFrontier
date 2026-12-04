package org.plugin.lastfrontier.world;

import java.util.Objects;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.plugin.lastfrontier.game.GameManager;

/** Keeps idle players in the permanent lobby without interfering with active participants. */
public final class WorldRoutingListener implements Listener {

  private final GameManager gameManager;
  private final MatchWorldCoordinator worlds;

  public WorldRoutingListener(GameManager gameManager, MatchWorldCoordinator worlds) {
    this.gameManager = Objects.requireNonNull(gameManager, "gameManager");
    this.worlds = Objects.requireNonNull(worlds, "worlds");
  }

  @EventHandler(priority = EventPriority.MONITOR)
  public void onPlayerJoin(PlayerJoinEvent event) {
    if (!gameManager.getState().isActive()) {
      worlds.returnPlayerToLobby(event.getPlayer());
    }
  }

  @EventHandler(priority = EventPriority.HIGHEST)
  public void onPlayerRespawn(PlayerRespawnEvent event) {
    if (!gameManager.getState().isActive()) {
      event.setRespawnLocation(worlds.lobbySpawn());
      worlds.applyLobbyGameMode(event.getPlayer());
    }
  }
}
