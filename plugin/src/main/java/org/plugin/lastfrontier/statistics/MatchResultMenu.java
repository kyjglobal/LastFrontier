package org.plugin.lastfrontier.statistics;

import java.util.List;
import java.util.Objects;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.plugin.java.JavaPlugin;
import org.plugin.lastfrontier.match.MatchOutcomeType;

/** Read-only team overview and paged player details for the most recent match. */
public final class MatchResultMenu implements Listener {

  public static final String OVERVIEW_TITLE = "LastFrontier 경기 결과";
  private static final int SIZE = 54;
  private static final int PLAYER_PAGE_SIZE = 45;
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
  private final CombatStatisticsService statistics;

  public MatchResultMenu(JavaPlugin plugin, CombatStatisticsService statistics) {
    this.plugin = Objects.requireNonNull(plugin, "plugin");
    this.statistics = Objects.requireNonNull(statistics, "statistics");
  }

  public boolean hasLastResult() {
    return statistics.lastResult().isPresent();
  }

  public void openLastResult(Player player) {
    statistics
        .lastResult()
        .ifPresentOrElse(
            snapshot -> openOverview(player, snapshot),
            () -> player.sendMessage(ChatColor.YELLOW + "아직 확인할 수 있는 경기 결과가 없습니다."));
  }

  /** Preserves the result title for two seconds before opening the interactive report. */
  public void showAfterTitle(MatchStatisticsSnapshot snapshot) {
    Bukkit.getScheduler()
        .runTaskLater(
            plugin,
            () -> {
              for (TeamMatchStatistics team : snapshot.teams()) {
                for (PlayerMatchStatistics playerResult : team.players()) {
                  Player player = Bukkit.getPlayer(playerResult.playerId());
                  if (player != null && player.isOnline()) {
                    openOverview(player, snapshot);
                  }
                }
              }
            },
            40L);
  }

  @EventHandler
  public void onClick(InventoryClickEvent event) {
    if (!(event.getView().getTopInventory().getHolder() instanceof ResultHolder holder)) {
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
    if (holder.teamId == null) {
      if (slot < holder.snapshot.teams().size()) {
        openTeam(player, holder.snapshot, holder.snapshot.teams().get(slot).teamId(), 0);
      }
      return;
    }
    TeamMatchStatistics team = findTeam(holder.snapshot, holder.teamId);
    int pageCount = pageCount(team.players().size());
    if (slot == 49) {
      openOverview(player, holder.snapshot);
    } else if (slot == 45 && holder.page > 0) {
      openTeam(player, holder.snapshot, holder.teamId, holder.page - 1);
    } else if (slot == 53 && holder.page + 1 < pageCount) {
      openTeam(player, holder.snapshot, holder.teamId, holder.page + 1);
    }
  }

  @EventHandler
  public void onDrag(InventoryDragEvent event) {
    if (event.getView().getTopInventory().getHolder() instanceof ResultHolder) {
      event.setCancelled(true);
    }
  }

  private void openOverview(Player player, MatchStatisticsSnapshot snapshot) {
    ResultHolder holder = new ResultHolder(snapshot, null, 0);
    Inventory inventory = Bukkit.createInventory(holder, SIZE, OVERVIEW_TITLE);
    holder.bind(inventory);
    for (int index = 0; index < snapshot.teams().size() && index < 45; index++) {
      TeamMatchStatistics team = snapshot.teams().get(index);
      boolean winner =
          snapshot.outcome().type() == MatchOutcomeType.VICTORY
              && Integer.valueOf(team.teamId()).equals(snapshot.outcome().winningTeamId());
      inventory.setItem(index, teamItem(team, winner));
    }
    inventory.setItem(
        49,
        item(
            snapshot.outcome().type() == MatchOutcomeType.VICTORY
                ? Material.NETHER_STAR
                : Material.PAPER,
            snapshot.outcome().type() == MatchOutcomeType.VICTORY
                ? ChatColor.GOLD.toString() + snapshot.outcome().winningTeamId() + "팀 승리"
                : ChatColor.YELLOW + "무승부",
            List.of(ChatColor.GRAY + "팀을 눌러 개인 전투 기록을 확인하세요.")));
    player.openInventory(inventory);
  }

  private void openTeam(
      Player player, MatchStatisticsSnapshot snapshot, int teamId, int requestedPage) {
    TeamMatchStatistics team = findTeam(snapshot, teamId);
    int pageCount = pageCount(team.players().size());
    int page = Math.max(0, Math.min(requestedPage, pageCount - 1));
    ResultHolder holder = new ResultHolder(snapshot, teamId, page);
    Inventory inventory =
        Bukkit.createInventory(holder, SIZE, "LastFrontier " + teamId + "팀 기록");
    holder.bind(inventory);
    int start = page * PLAYER_PAGE_SIZE;
    int end = Math.min(team.players().size(), start + PLAYER_PAGE_SIZE);
    for (int index = start; index < end; index++) {
      inventory.setItem(index - start, playerItem(team.players().get(index)));
    }
    if (page > 0) {
      inventory.setItem(45, item(Material.ARROW, ChatColor.WHITE + "이전 페이지", List.of()));
    }
    inventory.setItem(
        49,
        item(
            Material.BARRIER,
            ChatColor.WHITE + "팀 결과로 돌아가기",
            List.of(
                ChatColor.GRAY + "페이지 " + (page + 1) + "/" + pageCount,
                ChatColor.GRAY + "팀 피해량: " + formatDamage(team.damageDealt()),
                ChatColor.GRAY + "팀 처치: " + team.eliminations() + "명",
                ChatColor.GRAY + "팀 기절: " + team.downs() + "회")));
    if (page + 1 < pageCount) {
      inventory.setItem(53, item(Material.ARROW, ChatColor.WHITE + "다음 페이지", List.of()));
    }
    player.openInventory(inventory);
  }

  private ItemStack teamItem(TeamMatchStatistics team, boolean winner) {
    return item(
        TEAM_MATERIALS.get(Math.floorMod(team.teamId() - 1, TEAM_MATERIALS.size())),
        (winner ? ChatColor.GOLD + "★ " : teamColor(team.teamId()).toString())
            + team.teamId()
            + "팀",
        List.of(
            ChatColor.GRAY + "총 피해량: " + ChatColor.WHITE + formatDamage(team.damageDealt()),
            ChatColor.GRAY + "총 처치: " + ChatColor.WHITE + team.eliminations() + "명",
            ChatColor.GRAY + "총 기절: " + ChatColor.WHITE + team.downs() + "회",
            ChatColor.YELLOW + "클릭하여 개인 기록 보기"));
  }

  private ItemStack playerItem(PlayerMatchStatistics result) {
    ItemStack item = new ItemStack(Material.PLAYER_HEAD);
    SkullMeta meta = (SkullMeta) item.getItemMeta();
    meta.setOwningPlayer(Bukkit.getOfflinePlayer(result.playerId()));
    meta.setDisplayName(teamColor(result.teamId()) + result.playerName());
    meta.setLore(
        List.of(
            ChatColor.GRAY + "넣은 피해량: " + ChatColor.WHITE + formatDamage(result.damageDealt()),
            ChatColor.GRAY + "처치: " + ChatColor.WHITE + result.eliminations() + "명",
            ChatColor.GRAY + "기절: " + ChatColor.WHITE + result.downs() + "회"));
    item.setItemMeta(meta);
    return item;
  }

  private String formatDamage(double damage) {
    return String.format("%.1f (%.1f♥)", damage, damage / 2.0);
  }

  private TeamMatchStatistics findTeam(MatchStatisticsSnapshot snapshot, int teamId) {
    return snapshot.teams().stream()
        .filter(team -> team.teamId() == teamId)
        .findFirst()
        .orElseThrow(() -> new IllegalArgumentException("Unknown result team: " + teamId));
  }

  private int pageCount(int playerCount) {
    return Math.max(1, (playerCount + PLAYER_PAGE_SIZE - 1) / PLAYER_PAGE_SIZE);
  }

  private ItemStack item(Material material, String name, List<String> lore) {
    ItemStack item = new ItemStack(material);
    ItemMeta meta = item.getItemMeta();
    meta.setDisplayName(name);
    meta.setLore(lore);
    item.setItemMeta(meta);
    return item;
  }

  private ChatColor teamColor(int teamId) {
    ChatColor[] colors = {
      ChatColor.RED, ChatColor.BLUE, ChatColor.GREEN, ChatColor.YELLOW,
      ChatColor.AQUA, ChatColor.LIGHT_PURPLE, ChatColor.GOLD, ChatColor.DARK_AQUA,
      ChatColor.DARK_GREEN, ChatColor.DARK_PURPLE, ChatColor.DARK_RED, ChatColor.DARK_BLUE,
      ChatColor.WHITE, ChatColor.GRAY, ChatColor.LIGHT_PURPLE, ChatColor.DARK_GRAY
    };
    return colors[Math.floorMod(teamId - 1, colors.length)];
  }

  private static final class ResultHolder implements InventoryHolder {
    private final MatchStatisticsSnapshot snapshot;
    private final Integer teamId;
    private final int page;
    private Inventory inventory;

    private ResultHolder(MatchStatisticsSnapshot snapshot, Integer teamId, int page) {
      this.snapshot = snapshot;
      this.teamId = teamId;
      this.page = page;
    }

    private void bind(Inventory inventory) {
      this.inventory = inventory;
    }

    @Override
    public Inventory getInventory() {
      if (inventory == null) {
        throw new IllegalStateException("Result inventory is not bound");
      }
      return inventory;
    }
  }
}
