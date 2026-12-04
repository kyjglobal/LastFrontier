package org.plugin.lastfrontier.lobby;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.BooleanSupplier;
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

/** Two small lobby menus: a player-ready screen and a separate administrator setup screen. */
public final class LobbyMenu implements Listener {

  public static final String PLAYER_TITLE = "LastFrontier 경기 준비";
  public static final String ADMIN_TITLE = "LastFrontier 경기 설정";
  private static final int SIZE = 27;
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

  private final LobbyCoordinator coordinator;
  private Consumer<Player> stationMover = ignored -> {};
  private BooleanSupplier hasLastResult = () -> false;
  private Consumer<Player> lastResultOpener = ignored -> {};

  public LobbyMenu(LobbyCoordinator coordinator) {
    this.coordinator = Objects.requireNonNull(coordinator, "coordinator");
    coordinator.bindViewRefresher(this::refreshAll);
  }

  public void bindStationMover(Consumer<Player> stationMover) {
    this.stationMover = Objects.requireNonNull(stationMover, "stationMover");
  }

  public void bindLastResult(
      BooleanSupplier hasLastResult, Consumer<Player> lastResultOpener) {
    this.hasLastResult = Objects.requireNonNull(hasLastResult, "hasLastResult");
    this.lastResultOpener = Objects.requireNonNull(lastResultOpener, "lastResultOpener");
  }

  /** Clicking the physical station is the player's join action; no join command or extra button. */
  public void open(Player player) {
    if (coordinator.isMatchIdle() && coordinator.participant(player.getUniqueId()) == null) {
      String failure = coordinator.join(player);
      if (failure != null) {
        player.sendMessage(ChatColor.YELLOW + failure);
      }
    }
    openPlayerMenu(player);
  }

  public void refreshAll() {
    for (Player player : Bukkit.getOnlinePlayers()) {
      Inventory top = player.getOpenInventory().getTopInventory();
      if (top.getHolder() instanceof LobbyMenuHolder holder) {
        if (holder.type == MenuType.PLAYER) {
          renderPlayer(top, player);
        } else {
          renderAdmin(top, player);
        }
      }
    }
  }

  @EventHandler
  public void onClick(InventoryClickEvent event) {
    if (!(event.getView().getTopInventory().getHolder() instanceof LobbyMenuHolder holder)) {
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
    if (holder.type == MenuType.PLAYER) {
      handlePlayerClick(player, slot);
    } else {
      handleAdminClick(player, slot);
    }
  }

  @EventHandler
  public void onDrag(InventoryDragEvent event) {
    if (event.getView().getTopInventory().getHolder() instanceof LobbyMenuHolder) {
      event.setCancelled(true);
    }
  }

  private void handlePlayerClick(Player player, int slot) {
    if (!coordinator.isMatchIdle()) {
      player.sendMessage(ChatColor.YELLOW + "이미 경기가 진행 중입니다.");
      return;
    }
    String result = null;
    int teamId = teamIdForSlot(slot);
    if (teamId > 0 && coordinator.assignmentMode() == TeamAssignmentMode.DIRECT) {
      result = coordinator.selectTeam(player, teamId);
    } else if (slot == 18 && player.hasPermission(ADMIN_PERMISSION)) {
      openAdminMenu(player);
      return;
    } else if (slot == 22) {
      result = coordinator.toggleReady(player);
    } else if (slot == 24 && hasLastResult.getAsBoolean()) {
      lastResultOpener.accept(player);
      return;
    } else if (slot == 26) {
      result = coordinator.leave(player);
      if (result == null) {
        player.closeInventory();
        player.sendMessage(ChatColor.GRAY + "경기 대기 명단에서 나갔습니다.");
        return;
      }
    }
    showResult(player, result);
    refreshAll();
  }

  private void handleAdminClick(Player player, int slot) {
    if (!player.hasPermission(ADMIN_PERMISSION)) {
      player.closeInventory();
      return;
    }
    String result = null;
    if (slot == 10) {
      result = coordinator.changeTeamCount(-1);
    } else if (slot == 12) {
      result = coordinator.changeTeamCount(1);
    } else if (slot == 14) {
      result = coordinator.toggleAssignmentMode();
    } else if (slot == 16) {
      result = coordinator.forceStartSelectedPlayers();
    } else if (slot == 22) {
      player.closeInventory();
      stationMover.accept(player);
      return;
    } else if (slot == 26) {
      openPlayerMenu(player);
      return;
    }
    showResult(player, result);
    refreshAll();
  }

  private void openPlayerMenu(Player player) {
    LobbyMenuHolder holder = new LobbyMenuHolder(MenuType.PLAYER);
    Inventory inventory = Bukkit.createInventory(holder, SIZE, PLAYER_TITLE);
    holder.bind(inventory);
    renderPlayer(inventory, player);
    player.openInventory(inventory);
  }

  private void openAdminMenu(Player player) {
    LobbyMenuHolder holder = new LobbyMenuHolder(MenuType.ADMIN);
    Inventory inventory = Bukkit.createInventory(holder, SIZE, ADMIN_TITLE);
    holder.bind(inventory);
    renderAdmin(inventory, player);
    player.openInventory(inventory);
  }

  private void renderPlayer(Inventory inventory, Player viewer) {
    inventory.clear();
    if (!coordinator.isMatchIdle()) {
      inventory.setItem(
          13,
          item(
              Material.BARRIER,
              ChatColor.RED + "경기가 진행 중입니다",
              List.of(ChatColor.GRAY + "다음 경기 준비가 열릴 때까지 기다려 주세요."),
              false));
      return;
    }

    LobbyParticipantView participant = coordinator.participant(viewer.getUniqueId());
    if (coordinator.assignmentMode() == TeamAssignmentMode.DIRECT) {
      List<Integer> slots = teamSlots(coordinator.teamCount());
      for (int index = 0; index < slots.size(); index++) {
        int teamId = index + 1;
        boolean selected =
            participant != null && Integer.valueOf(teamId).equals(participant.selectedTeamId());
        inventory.setItem(slots.get(index), teamItem(teamId, selected));
      }
    } else {
      inventory.setItem(
          13,
          item(
              Material.ENDER_EYE,
              ChatColor.AQUA + "전체 랜덤 팀 배정",
              List.of(
                  ChatColor.GRAY + "선택한 " + coordinator.teamCount() + "개 팀에 균등 배정됩니다.",
                  ChatColor.GRAY + "아래 준비 버튼만 누르면 됩니다."),
              false));
    }

    if (viewer.hasPermission(ADMIN_PERMISSION)) {
      inventory.setItem(
          18,
          item(
              Material.COMPARATOR,
              ChatColor.GOLD + "관리자 경기 설정",
              List.of(ChatColor.GRAY + "팀 수와 배정 방식을 변경합니다."),
              false));
    }

    boolean ready = participant != null && participant.state() == LobbyParticipantState.READY;
    String selectedTeam =
        participant == null || participant.selectedTeamId() == null
            ? "없음"
            : participant.selectedTeamId() + "팀";
    inventory.setItem(
        20,
        item(
            Material.PAPER,
            ChatColor.WHITE + "현재 상태",
            List.of(
                ChatColor.GRAY + "배정: " + ChatColor.WHITE + coordinator.assignmentMode().displayName(),
                ChatColor.GRAY + "선택 팀: " + ChatColor.WHITE + selectedTeam,
                ChatColor.GRAY
                    + "준비: "
                    + ChatColor.WHITE
                    + coordinator.readyCount()
                    + "/"
                    + coordinator.participantCount(),
                coordinator.isCountingDown()
                    ? ChatColor.GOLD + "시작까지 " + coordinator.countdownRemaining() + "초"
                    : ChatColor.GRAY + "다른 참가자를 기다리는 중"),
            false));
    inventory.setItem(
        22,
        item(
            ready ? Material.GRAY_DYE : Material.LIME_DYE,
            ready ? ChatColor.YELLOW + "준비 취소" : ChatColor.GREEN + "준비 완료",
            List.of(
                ready
                    ? ChatColor.GRAY + "클릭하면 대기 상태로 돌아갑니다."
                    : coordinator.assignmentMode() == TeamAssignmentMode.RANDOM
                        ? ChatColor.GRAY + "랜덤 팀 배정으로 준비합니다."
                        : ChatColor.GRAY + "선택한 팀으로 준비합니다."),
            ready));
    if (hasLastResult.getAsBoolean()) {
      inventory.setItem(
          24,
          item(
              Material.BOOK,
              ChatColor.GOLD + "지난 경기 결과",
              List.of(ChatColor.GRAY + "팀별 피해량, 처치, 기절 기록을 확인합니다."),
              false));
    }
    inventory.setItem(
        26,
        item(
            Material.BARRIER,
            ChatColor.RED + "경기 참가 취소",
            List.of(ChatColor.GRAY + "대기 명단에서 나갑니다."),
            false));
  }

  private void renderAdmin(Inventory inventory, Player viewer) {
    inventory.clear();
    if (!viewer.hasPermission(ADMIN_PERMISSION)) {
      return;
    }
    inventory.setItem(
        10,
        item(
            Material.RED_CONCRETE,
            ChatColor.RED + "팀 수 감소",
            List.of(ChatColor.GRAY + "현재 " + coordinator.teamCount() + "팀"),
            false));
    inventory.setItem(
        11,
        item(
            Material.NETHER_STAR,
            ChatColor.GOLD + "현재 " + coordinator.teamCount() + "팀",
            List.of(ChatColor.GRAY + "선택 가능 범위: 1~16팀"),
            false));
    inventory.setItem(
        12,
        item(
            Material.LIME_CONCRETE,
            ChatColor.GREEN + "팀 수 증가",
            List.of(ChatColor.GRAY + "현재 " + coordinator.teamCount() + "팀"),
            false));
    inventory.setItem(
        14,
        item(
            Material.REPEATER,
            ChatColor.AQUA + "배정 방식: " + coordinator.assignmentMode().displayName(),
            List.of(
                ChatColor.GRAY + "클릭하여 직접 선택/전체 랜덤을 전환합니다.",
                ChatColor.YELLOW + "변경하면 모든 준비가 취소됩니다."),
            false));
    inventory.setItem(
        16,
        item(
            Material.CLOCK,
            ChatColor.GOLD + "선택 인원으로 경기 시작",
            List.of(
                ChatColor.GRAY + "준비 상태를 무시하고 구성 조건을 검사합니다.",
                ChatColor.YELLOW.toString()
                    + coordinator.countdownDurationSeconds()
                    + "초 카운트다운 후 경기 월드로 이동합니다."),
            false));
    inventory.setItem(
        22,
        item(
            Material.ARMOR_STAND,
            ChatColor.YELLOW + "단말기를 현재 위치로 이동",
            List.of(ChatColor.GRAY + "메뉴를 닫고 현재 위치에 다시 생성합니다."),
            false));
    inventory.setItem(
        26,
        item(
            Material.ARROW,
            ChatColor.WHITE + "준비 화면으로 돌아가기",
            List.of(),
            false));
  }

  private ItemStack teamItem(int teamId, boolean selected) {
    List<String> lore = new ArrayList<>();
    lore.add(
        ChatColor.GRAY
            + "인원: "
            + ChatColor.WHITE
            + coordinator.teamSize(teamId)
            + "/"
            + coordinator.teamCapacity(teamId));
    lore.add(
        selected
            ? ChatColor.GREEN + "현재 선택한 팀입니다."
            : ChatColor.YELLOW + "클릭하여 선택합니다.");
    return item(
        TEAM_MATERIALS.get(teamId - 1),
        teamColor(teamId) + Integer.toString(teamId) + "팀",
        lore,
        selected);
  }

  static List<Integer> teamSlots(int teamCount) {
    List<Integer> slots = new ArrayList<>(teamCount);
    int firstRowCount = Math.min(9, teamCount);
    int firstStart = (9 - firstRowCount) / 2;
    for (int index = 0; index < firstRowCount; index++) {
      slots.add(firstStart + index);
    }
    int secondRowCount = teamCount - firstRowCount;
    int secondStart = 9 + (9 - secondRowCount) / 2;
    for (int index = 0; index < secondRowCount; index++) {
      slots.add(secondStart + index);
    }
    return slots;
  }

  private int teamIdForSlot(int slot) {
    List<Integer> slots = teamSlots(coordinator.teamCount());
    int index = slots.indexOf(slot);
    return index < 0 ? -1 : index + 1;
  }

  private void showResult(Player player, String result) {
    if (result != null) {
      player.sendMessage(ChatColor.YELLOW + result);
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

  private enum MenuType {
    PLAYER,
    ADMIN
  }

  private static final class LobbyMenuHolder implements InventoryHolder {
    private final MenuType type;
    private Inventory inventory;

    private LobbyMenuHolder(MenuType type) {
      this.type = type;
    }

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
