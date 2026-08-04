package org.plugin.lastfrontier.command;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.logging.Level;
import java.util.Optional;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.Location;
import org.plugin.lastfrontier.LastFrontier;
import org.plugin.lastfrontier.border.BorderCoordinator;
import org.plugin.lastfrontier.game.GameManager;
import org.plugin.lastfrontier.game.GameState;
import org.plugin.lastfrontier.match.MatchCoordinator;
import org.plugin.lastfrontier.downed.DownedCoordinator;
import org.plugin.lastfrontier.management.DiagnosticService;
import org.plugin.lastfrontier.management.GameStartCheck;
import org.plugin.lastfrontier.management.GameStartValidator;
import org.plugin.lastfrontier.management.ManagementSettings;
import org.plugin.lastfrontier.team.TeamCoordinator;
import org.plugin.lastfrontier.resource.StartingKitService;
import org.plugin.lastfrontier.resource.SupplyCoordinator;
import org.plugin.lastfrontier.ui.UiCoordinator;

/** Handles administrator commands for the current battle royale game. */
public final class LastFrontierCommand implements CommandExecutor, TabCompleter {

  private static final String ADMIN_PERMISSION = "lastfrontier.admin";
  private static final List<String> SUBCOMMANDS =
      List.of("start", "stop", "status", "debug", "border", "supply", "kit");
  private static final List<String> BORDER_SUBCOMMANDS = List.of("status", "next");
  private static final List<String> SUPPLY_SUBCOMMANDS = List.of("spawn", "status");
  private static final List<String> KIT_SUBCOMMANDS = List.of("edit", "give", "status");

  private final LastFrontier plugin;
  private final GameManager gameManager;
  private final TeamCoordinator teamCoordinator;
  private final BorderCoordinator borderCoordinator;
  private final MatchCoordinator matchCoordinator;
  private final DownedCoordinator downedCoordinator;
  private final UiCoordinator uiCoordinator;
  private final SupplyCoordinator supplyCoordinator;
  private final StartingKitService startingKitService;
  private final GameStartValidator gameStartValidator;
  private final DiagnosticService diagnosticService;
  private final ManagementSettings managementSettings;

  public LastFrontierCommand(
      LastFrontier plugin,
      GameManager gameManager,
      TeamCoordinator teamCoordinator,
      BorderCoordinator borderCoordinator,
      MatchCoordinator matchCoordinator,
      DownedCoordinator downedCoordinator,
      UiCoordinator uiCoordinator,
      SupplyCoordinator supplyCoordinator,
      StartingKitService startingKitService,
      GameStartValidator gameStartValidator,
      DiagnosticService diagnosticService,
      ManagementSettings managementSettings) {
    this.plugin = plugin;
    this.gameManager = gameManager;
    this.teamCoordinator = teamCoordinator;
    this.borderCoordinator = borderCoordinator;
    this.matchCoordinator = matchCoordinator;
    this.downedCoordinator = downedCoordinator;
    this.uiCoordinator = uiCoordinator;
    this.supplyCoordinator = supplyCoordinator;
    this.startingKitService = startingKitService;
    this.gameStartValidator = gameStartValidator;
    this.diagnosticService = diagnosticService;
    this.managementSettings = managementSettings;
  }

  @Override
  public boolean onCommand(
      CommandSender sender, Command command, String label, String[] arguments) {
    if (!sender.hasPermission(ADMIN_PERMISSION)) {
      sender.sendMessage(ChatColor.RED + "이 명령을 실행할 관리자 권한이 없습니다.");
      return true;
    }
    try {
      if (arguments.length == 1) {
        return switch (arguments[0].toLowerCase(Locale.ROOT)) {
          case "start" -> startGame(sender);
          case "stop" -> stopGame(sender);
          case "status" -> showStatus(sender);
          case "debug" -> showDebug(sender);
          default -> {
            sendUsage(sender, label);
            yield true;
          }
        };
      }
      if (arguments.length == 2 && arguments[0].equalsIgnoreCase("border")) {
        return switch (arguments[1].toLowerCase(Locale.ROOT)) {
          case "status" -> showBorderStatus(sender);
          case "next" -> forceNextBorder(sender);
          default -> {
            sendUsage(sender, label);
            yield true;
          }
        };
      }
      if (arguments.length == 2 && arguments[0].equalsIgnoreCase("supply")) {
        return switch (arguments[1].toLowerCase(Locale.ROOT)) {
          case "spawn" -> forceSupply(sender);
          case "status" -> showSupplyStatus(sender);
          default -> {
            sendUsage(sender, label);
            yield true;
          }
        };
      }
      if (arguments.length == 2 && arguments[0].equalsIgnoreCase("kit")) {
        return switch (arguments[1].toLowerCase(Locale.ROOT)) {
          case "edit" -> editKit(sender);
          case "give" -> giveKit(sender);
          case "status" -> showKitStatus(sender);
          default -> {
            sendUsage(sender, label);
            yield true;
          }
        };
      }
      sendUsage(sender, label);
      return true;
    } catch (RuntimeException exception) {
      plugin.getLogger().log(
          Level.SEVERE,
          "[LF-CMD-001] Command failed: sender="
              + sender.getName()
              + ", state="
              + gameManager.getState()
              + ", command=/"
              + label
              + ' '
              + String.join(" ", arguments)
              + ", debug="
              + managementSettings.debugEnabled(),
          exception);
      sender.sendMessage(
          ChatColor.RED + "명령 처리 중 오류가 발생했습니다. 게임 상태는 안전하게 정리됩니다.");
      return true;
    }
  }

  @Override
  public List<String> onTabComplete(
      CommandSender sender, Command command, String alias, String[] arguments) {
    if (!sender.hasPermission(ADMIN_PERMISSION)) {
      return List.of();
    }
    if (arguments.length == 1) {
      return matching(SUBCOMMANDS, arguments[0]);
    }
    if (arguments.length == 2 && arguments[0].equalsIgnoreCase("border")) {
      return matching(BORDER_SUBCOMMANDS, arguments[1]);
    }
    if (arguments.length == 2 && arguments[0].equalsIgnoreCase("supply")) {
      return matching(SUPPLY_SUBCOMMANDS, arguments[1]);
    }
    if (arguments.length == 2 && arguments[0].equalsIgnoreCase("kit")) {
      return matching(KIT_SUBCOMMANDS, arguments[1]);
    }
    return List.of();
  }

  private boolean startGame(CommandSender sender) {
    if (gameManager.getState().isActive()) {
      sender.sendMessage(
          ChatColor.YELLOW + "이미 게임이 진행 중입니다. 현재 상태: " + gameManager.getState());
      return true;
    }
    int onlinePlayers = Bukkit.getOnlinePlayers().size();
    GameStartCheck startCheck =
        gameStartValidator.validate(
            onlinePlayers, Bukkit.getWorld(gameStartValidator.worldName()) != null);
    if (!startCheck.allowed()) {
      plugin
          .getLogger()
          .warning(
              "[LF-START-001] Game start rejected: state="
                  + gameManager.getState()
                  + ", online="
                  + onlinePlayers
                  + ", reason="
                  + startCheck.reason());
      sender.sendMessage(ChatColor.YELLOW + "게임을 시작할 수 없습니다: " + startCheck.reason());
      return true;
    }
    if (!gameManager.startGame()) {
      sender.sendMessage(ChatColor.YELLOW + "게임 시작 상태가 변경되어 요청을 처리하지 못했습니다.");
      return true;
    }
    sender.sendMessage(
        ChatColor.GREEN
            + "게임을 시작했습니다. 현재 상태: "
            + gameManager.getState()
            + ChatColor.GRAY
            + " | "
            + teamCoordinator.rosterSummary()
            + " | "
            + borderCoordinator.statusSummary()
            + " | "
            + matchCoordinator.statusSummary()
            + " | "
            + downedCoordinator.statusSummary()
            + " | "
            + uiCoordinator.statusSummary()
            + " | "
            + supplyCoordinator.statusSummary());
    return true;
  }

  private boolean stopGame(CommandSender sender) {
    if (!gameManager.stopGame()) {
      sender.sendMessage(
          ChatColor.YELLOW + "종료할 게임이 없습니다. 현재 상태: " + gameManager.getState());
      return true;
    }
    sender.sendMessage(
        ChatColor.GREEN + "게임을 안전하게 종료했습니다. 현재 상태: " + gameManager.getState());
    return true;
  }

  private boolean showStatus(CommandSender sender) {
    sender.sendMessage(
        ChatColor.AQUA
            + "LastFrontier 상태: "
            + gameManager.getState()
            + ChatColor.GRAY
            + " | 등록 작업: "
            + gameManager.getRegisteredTaskCount()
            + " | "
            + teamCoordinator.rosterSummary()
            + " | "
            + borderCoordinator.statusSummary()
            + " | "
            + matchCoordinator.statusSummary()
            + " | "
            + downedCoordinator.statusSummary()
            + " | "
            + uiCoordinator.statusSummary()
            + " | "
            + supplyCoordinator.statusSummary());
    return true;
  }

  private boolean showDebug(CommandSender sender) {
    sender.sendMessage(ChatColor.GOLD + "LastFrontier 관리자 진단");
    for (String line : diagnosticService.snapshot()) {
      sender.sendMessage(ChatColor.GRAY + " - " + ChatColor.WHITE + line);
    }
    return true;
  }

  private boolean showBorderStatus(CommandSender sender) {
    sender.sendMessage(ChatColor.AQUA + borderCoordinator.statusSummary());
    return true;
  }

  private boolean forceNextBorder(CommandSender sender) {
    if (gameManager.getState() != GameState.RUNNING) {
      sender.sendMessage(ChatColor.YELLOW + "게임이 RUNNING 상태일 때만 자기장을 진행할 수 있습니다.");
      return true;
    }
    if (!borderCoordinator.forceNextStage()) {
      sender.sendMessage(ChatColor.YELLOW + "이미 마지막 자기장 단계입니다.");
      return true;
    }
    sender.sendMessage(
        ChatColor.GREEN + "자기장을 다음 단계로 강제 전환했습니다. " + borderCoordinator.statusSummary());
    return true;
  }

  private boolean forceSupply(CommandSender sender) {
    if (gameManager.getState() != GameState.RUNNING) {
      sender.sendMessage(ChatColor.YELLOW + "보급은 RUNNING 상태에서만 생성할 수 있습니다.");
      return true;
    }
    Optional<Location> location = supplyCoordinator.spawnNow();
    if (location.isEmpty()) {
      sender.sendMessage(ChatColor.YELLOW + "안전한 보급 위치를 찾지 못했습니다.");
      return true;
    }
    sender.sendMessage(ChatColor.GREEN + "보급 상자를 생성했습니다.");
    return true;
  }

  private boolean showSupplyStatus(CommandSender sender) {
    sender.sendMessage(ChatColor.AQUA + supplyCoordinator.statusSummary());
    return true;
  }

  private boolean editKit(CommandSender sender) {
    Player player = requireIdlePlayer(sender);
    if (player != null) {
      startingKitService.openEditor(player);
    }
    return true;
  }

  private boolean giveKit(CommandSender sender) {
    Player player = requireIdlePlayer(sender);
    if (player != null) {
      startingKitService.give(player);
      player.sendMessage(ChatColor.GREEN + "저장된 시작 장비를 지급했습니다.");
    }
    return true;
  }

  private boolean showKitStatus(CommandSender sender) {
    sender.sendMessage(
        ChatColor.AQUA + "저장된 시작 장비 슬롯: " + startingKitService.itemCount() + "/54");
    return true;
  }

  private Player requireIdlePlayer(CommandSender sender) {
    if (!(sender instanceof Player player)) {
      sender.sendMessage(ChatColor.YELLOW + "이 명령은 게임 안의 플레이어만 사용할 수 있습니다.");
      return null;
    }
    if (gameManager.getState() != GameState.IDLE) {
      sender.sendMessage(ChatColor.YELLOW + "시작 장비는 게임이 IDLE일 때만 편집하거나 지급할 수 있습니다.");
      return null;
    }
    return player;
  }

  private List<String> matching(List<String> candidates, String rawPrefix) {
    String prefix = rawPrefix.toLowerCase(Locale.ROOT);
    List<String> matches = new ArrayList<>();
    for (String candidate : candidates) {
      if (candidate.startsWith(prefix)) {
        matches.add(candidate);
      }
    }
    return matches;
  }

  private void sendUsage(CommandSender sender, String label) {
    sender.sendMessage(
        ChatColor.YELLOW
            + "사용법: /"
            + label
            + " <start|stop|status|debug|border <status|next>|supply <spawn|status>|kit <edit|give|status>>");
  }
}
