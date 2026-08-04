package org.plugin.lastfrontier.compass;

import java.util.List;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

/** Opens the one-row compass target selection menu. */
public final class CompassMenu {

  public static final int INVENTORY_SIZE = 9;
  public static final String TITLE = ChatColor.DARK_GREEN + "나침반 목표 선택";

  public void open(Player player) {
    CompassMenuHolder holder = new CompassMenuHolder();
    Inventory inventory = Bukkit.createInventory(holder, INVENTORY_SIZE, TITLE);
    holder.bind(inventory);
    inventory.setItem(
        CompassMenuOption.BORDER.slot(),
        menuItem(
            Material.COMPASS,
            ChatColor.GREEN + "자기장 중앙 추적",
            ChatColor.GRAY + "다음 자기장 중앙을 가리킵니다."));
    inventory.setItem(
        CompassMenuOption.SUPPLY.slot(),
        menuItem(
            Material.CHEST,
            ChatColor.GOLD + "가장 가까운 보급상자 추적",
            ChatColor.GRAY + "현재 위치에서 가장 가까운 활성 보급을 가리킵니다."));
    player.openInventory(inventory);
  }

  public boolean isMenu(Inventory inventory) {
    return inventory.getHolder() instanceof CompassMenuHolder;
  }

  private ItemStack menuItem(Material material, String name, String description) {
    ItemStack item = new ItemStack(material);
    ItemMeta meta = item.getItemMeta();
    if (meta == null) {
      throw new IllegalStateException("Menu item metadata is unavailable for " + material);
    }
    meta.setDisplayName(name);
    meta.setLore(List.of(description, ChatColor.YELLOW + "클릭하여 목표로 설정"));
    item.setItemMeta(meta);
    return item;
  }

  private static final class CompassMenuHolder implements InventoryHolder {

    private Inventory inventory;

    void bind(Inventory inventory) {
      this.inventory = inventory;
    }

    @Override
    public Inventory getInventory() {
      if (inventory == null) {
        throw new IllegalStateException("Compass menu inventory is not bound yet");
      }
      return inventory;
    }
  }
}
