package org.plugin.lastfrontier.lobby;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.java.JavaPlugin;

/** Chest-style lobby UI for joining, selecting a team, readying and administrator setup. */
public final class LobbyMenu implements Listener {

  public static final String TITLE = "LastFrontier 경기 준비";
  private static final int SIZE = 54;
  private static final String ADMIN_PERMISSION = "lastfrontier.admin";
  private static final List<Material> TEAM_MATERIALS =
      List.of(
          Material.RED_WOOL,
          Material.BLUE_WOOL,
          Material.LIME_WOOL,
          Material.YELLOW_WOOL,
          Material.CYAN_WOOL,
          Material.MAGENTA_WOOL,
          Material.ORANGE_WOOL,
          Material.LIGHT_BLUE_WOOL,
          Material.GREEN_WOOL,
          Material.PURPLE_WOOL,
          Material.BROWN_WOOL,
          Material.LIGHT_GRAY_WOOL,
          Material.WHITE_WOOL,
          Material.GRAY_WOOL,
          Material.PINK_WOOL,
          Material.BLACK_WOOL);

  private final JavaPlugin plugin;
  private final LobbyCoordinator coordinator;
  private Consumer<Player> stationMover = ignored -> {};

  public LobbyMenu(JavaPlugin plugin, LobbyCoordinator coordinator) {
    this.plugin = Objects.requireNonNull(plugin, "plugin");
    this.coordinator = Objects.requireNonNull(coordinator, "coordinator");
    coordinator.bindViewRefresher(this::refreshAll);
  }

  public void bindStationMover(Consumer<Player> stationMover) {
    this.stationMover = Objects.requireNonNull(stationMover, "stationMover");
  }

  public void open(Player player) {
    LobbyMenuHolder holder = new LobbyMenuHolder();
    Inventory inventory = Bukkit.createInventory(holder, SIZE, TITLE);
    holder.bind(inventory);
    render(inventory, player);
    player.openInventory(inventory);
  }

  public void refreshAll() {
    for (Player player : Bukkit.getOnlinePlayers()) {
      Inventory top = player.getOpenInventory().getTopInventory();
      if (top.getHolder() instanceof LobbyMenuHolder) {
        render(top, player);
      }
    }
  }

  @EventHandler
  public void onClick(InventoryClickEvent event) {
    if (!(event.getView().getTopInventory().getHolder() instanceof LobbyMenuHolder)) {
      return;
    }
    event.setCancelled(true);
    if (!(event.getWhoClicked() instanceof Player player)) {
      return;
    }
    int slot = event.getRawSlot();
    if (slot < 0 || slot >= SIZE) {
      return;
    }

    String result = null;
    if (slot >= 0 && slot < coordinator.teamCount()) {
      if (coordinator.participant(player.getUniqueId()) == null) {
        result = coordinator.join(player);
      }
      if (result == null) {
        result = coordinator.selectTeam(player, slot + 1);
      }
    } else if (slot == 27) {
      result =
          coordinator.participant(player.getUniqueId()) == null
              ? coordinator.join(player)
              : coordinator.leave(player);
    } else if (slot == 31) {
      result = coordinator.toggleReady(player);
    } else if (player.hasPermission(ADMIN_PERMISSION) && slot == 45) {
      result = coordinator.changeTeamCount(-1);
    } else if (player.hasPermission(ADMIN_PERMISSION) && slot == 47) {
      result = coordinator.changeTeamCount(1);
    } else if (player.hasPermission(ADMIN_PERMISSION) && slot == 49) {
      result = coordinator.toggleAssignmentMode();
    } else if (player.hasPermission(ADMIN_PERMISSION) && slot == 51) {
      result = coordinator.forceStartSelectedPlayers();
    } else if (player.hasPermission(ADMIN_PERMISSION) && slot == 53) {
      player.closeInventory();
      stationMover.accept(player);
      return;
    }

    if (result != null) {
      player.sendMessage(ChatColor.YELLOW + result);
    }
    refreshAll();
  }

  @EventHandler
  public void onDrag(InventoryDragEvent event) {
    if (event.getView().getTopInventory().getHolder() instanceof LobbyMenuHolder) {
      event.setCancelled(true);
    }
  }

  private void render(Inventory inventory, Player viewer) {
    inventory.clear();
    LobbyParticipantView participant = coordinator.participant(viewer.getUniqueId());
    for (int teamId = 1; teamId <= coordinator.teamCount(); teamId++) {
      boolean selected =
          participant != null && Integer.valueOf(teamId).equals(participant.selectedTeamId());
      List<String> lore = new ArrayList<>();
      lore.add(
          ChatColor.GRAY
              + "인원: "
              + ChatColor.WHITE
              + coordinator.teamSize(teamId)
              + "/"
              + coordinator.teamCapacity(teamId));
      if (coordinator.assignmentMode() == TeamAssignmentMode.RANDOM) {
        lore.add(ChatColor.YELLOW + "경기 시작 시 전체 랜덤으로 배정됩니다.");
      } else if (selected) {
        lore.add(ChatColor.GREEN + "현재 선택한 팀입니다.");
      } else {
        lore.add(ChatColor.YELLOW + "클릭하여 이 팀을 선택합니다.");
      }
      inventory.setItem(
          teamId - 1,
          item(
              TEAM_MATERIALS.get(teamId - 1),
              teamColor(teamId) + Integer.toString(teamId) + "팀",
              lore,
              selected));
    }

    boolean joined = participant != null;
    inventory.setItem(
        27,
        item(
            joined ? Material.BARRIER : Material.EMERALD,
            joined ? ChatColor.RED + "경기 참가 취소" : ChatColor.GREEN + "경기 참가",
            List.of(
                joined
                    ? ChatColor.GRAY + "대기 명단에서 나갑니다."
                    : ChatColor.GRAY + "이번 경기 대기 명단에 참가합니다."),
            false));

    String assignmentText =
        coordinator.assignmentMode() == TeamAssignmentMode.DIRECT
            ? "팀 버튼을 눌러 직접 선택"
            : "경기 시작 시 팀원 전체 랜덤 배정";
    inventory.setItem(
        29,
        item(
            coordinator.assignmentMode() == TeamAssignmentMode.DIRECT
                ? Material.COMPASS
                : Material.ENDER_EYE,
            ChatColor.AQUA + "팀 배정: " + coordinator.assignmentMode().displayName(),
            List.of(ChatColor.GRAY + assignmentText),
            false));

    boolean ready = participant != null && participant.state() == LobbyParticipantState.READY;
    inventory.setItem(
        31,
        item(
            ready ? Material.GRAY_DYE : Material.LIME_DYE,
            ready ? ChatColor.YELLOW + "준비 취소" : ChatColor.GREEN + "준비 완료",
            List.of(
                ready
                    ? ChatColor.GRAY + "클릭하면 대기 상태로 돌아갑니다."
                    : ChatColor.GRAY + "팀 선택을 확정하고 준비합니다."),
            ready));

    String countdown =
        coordinator.isCountingDown()
            ? ChatColor.GOLD + "시작까지 " + coordinator.countdownRemaining() + "초"
            : ChatColor.GRAY + "참가자들의 준비를 기다리는 중";
    inventory.setItem(
        33,
        item(
            Material.PAPER,
            ChatColor.WHITE + "대기실 현황",
            List.of(
                ChatColor.GRAY + "참가: " + ChatColor.WHITE + coordinator.participantCount() + "명",
                ChatColor.GRAY + "준비: " + ChatColor.WHITE + coordinator.readyCount() + "명",
                ChatColor.GRAY + "팀 수: " + ChatColor.WHITE + coordinator.teamCount() + "팀",
                countdown),
            false));

    if (viewer.hasPermission(ADMIN_PERMISSION)) {
      inventory.setItem(
          45,
          item(
              Material.RED_CONCRETE,
              ChatColor.RED + "팀 수 감소",
              List.of(ChatColor.GRAY + "현재 " + coordinator.teamCount() + "팀"),
              false));
      inventory.setItem(
          46,
          item(
              Material.NETHER_STAR,
              ChatColor.GOLD + "관리자 경기 설정",
              List.of(ChatColor.GRAY + "팀 수와 배정 방식을 설정합니다."),
              false));
      inventory.setItem(
          47,
          item(
              Material.LIME_CONCRETE,
              ChatColor.GREEN + "팀 수 증가",
              List.of(ChatColor.GRAY + "현재 " + coordinator.teamCount() + "팀"),
              false));
      inventory.setItem(
          49,
          item(
              Material.REPEATER,
              ChatColor.AQUA + "배정 방식 변경",
              List.of(
                  ChatColor.GRAY + "현재: " + coordinator.assignmentMode().displayName(),
                  ChatColor.YELLOW + "변경하면 모든 준비 상태가 해제됩니다."),
              false));
      inventory.setItem(
          51,
          item(
              Material.CLOCK,
              ChatColor.GOLD + "선택 인원으로 즉시 시작",
              List.of(ChatColor.GRAY + "준비 상태를 무시하지만 팀 구성 조건은 검사합니다."),
              false));
      inventory.setItem(
          53,
          item(
              Material.ARMOR_STAND,
              ChatColor.YELLOW + "단말기를 현재 위치로 이동",
              List.of(ChatColor.GRAY + "관리자 전용 설정입니다."),
              false));
    }
  }

  private ItemStack item(
      Material material, String name, List<String> lore, boolean glowing) {
    ItemStack item = new ItemStack(material);
    ItemMeta meta = item.getItemMeta();
    meta.setDisplayName(name);
    meta.setLore(lore);
    meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
    if (glowing) {
      meta.addEnchant(Enchantment.DURABILITY, 1, true);
      meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);
    }
    item.setItemMeta(meta);
    return item;
  }

  private ChatColor teamColor(int teamId) {
    ChatColor[] colors = {
      ChatColor.RED,
      ChatColor.BLUE,
      ChatColor.GREEN,
      ChatColor.YELLOW,
      ChatColor.AQUA,
      ChatColor.LIGHT_PURPLE,
      ChatColor.GOLD,
      ChatColor.DARK_AQUA,
      ChatColor.DARK_GREEN,
      ChatColor.DARK_PURPLE,
      ChatColor.DARK_RED,
      ChatColor.DARK_BLUE,
      ChatColor.WHITE,
      ChatColor.GRAY,
      ChatColor.LIGHT_PURPLE,
      ChatColor.DARK_GRAY
    };
    return colors[teamId - 1];
  }

  private static final class LobbyMenuHolder implements InventoryHolder {
    private Inventory inventory;

    private void bind(Inventory inventory) {
      this.inventory = inventory;
    }

    @Override
    public Inventory getInventory() {
      if (inventory == null) {
        throw new IllegalStateException("Lobby menu inventory is not bound");
      }
      return inventory;
    }
  }
}
