package org.plugin.lastfrontier.lobby;

import java.util.Objects;
import org.bukkit.ChatColor;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.plugin.lastfrontier.game.GameManager;
import org.plugin.lastfrontier.game.GameState;

/** Keeps the pre-game roster valid and tells idle players how to join without commands. */
public final class LobbyListener implements Listener {

  private final GameManager gameManager;
  private final LobbyCoordinator coordinator;

  public LobbyListener(GameManager gameManager, LobbyCoordinator coordinator) {
    this.gameManager = Objects.requireNonNull(gameManager, "gameManager");
    this.coordinator = Objects.requireNonNull(coordinator, "coordinator");
  }

  @EventHandler(priority = EventPriority.MONITOR)
  public void onJoin(PlayerJoinEvent event) {
    if (gameManager.getState() == GameState.IDLE) {
      event
          .getPlayer()
          .sendMessage(
              ChatColor.GOLD
                  + "[LastFrontier] "
                  + ChatColor.WHITE
                  + "로비의 '팀 선택 및 준비' 단말기를 눌러 경기에 참가하세요.");
    }
  }

  @EventHandler
  public void onQuit(PlayerQuitEvent event) {
    coordinator.handleQuit(event.getPlayer());
  }
}
