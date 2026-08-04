package org.plugin.lastfrontier.resource;

import java.util.logging.Level;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.plugin.java.JavaPlugin;

/** Saves the 54-slot kit whenever an editor inventory closes. */
public final class StartingKitListener implements Listener {

  private final JavaPlugin plugin;
  private final StartingKitService kitService;

  public StartingKitListener(JavaPlugin plugin, StartingKitService kitService) {
    this.plugin = plugin;
    this.kitService = kitService;
  }

  @EventHandler
  public void onInventoryClose(InventoryCloseEvent event) {
    if (!kitService.isEditor(event.getInventory())) {
      return;
    }
    try {
      kitService.saveEditor(event.getInventory());
      if (event.getPlayer() instanceof Player player) {
        player.sendMessage(ChatColor.GREEN + "시작 장비를 저장했습니다.");
      }
    } catch (RuntimeException exception) {
      plugin.getLogger().log(Level.SEVERE, "Failed to save the starting-kit editor.", exception);
      if (event.getPlayer() instanceof Player player) {
        player.sendMessage(ChatColor.RED + "시작 장비 저장에 실패했습니다. 서버 로그를 확인하세요.");
      }
    }
  }
}
