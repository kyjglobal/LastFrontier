package org.plugin.lastfrontier.command;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.logging.Level;
import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.plugin.lastfrontier.LastFrontier;
import org.plugin.lastfrontier.border.BorderCoordinator;
import org.plugin.lastfrontier.game.GameManager;
import org.plugin.lastfrontier.game.GameState;
import org.plugin.lastfrontier.match.MatchCoordinator;
import org.plugin.lastfrontier.team.TeamCoordinator;
import org.plugin.lastfrontier.ui.UiCoordinator;

/** Handles administrator commands for the current battle royale game. */
public final class LastFrontierCommand implements CommandExecutor, TabCompleter {

  private static final List<String> SUBCOMMANDS = List.of("start", "stop", "status", "border");
  private static final List<String> BORDER_SUBCOMMANDS = List.of("status", "next");

  private final LastFrontier plugin;
  private final GameManager gameManager;
  private final TeamCoordinator teamCoordinator;
  private final BorderCoordinator borderCoordinator;
  private final MatchCoordinator matchCoordinator;
  private final UiCoordinator uiCoordinator;

  public LastFrontierCommand(
      LastFrontier plugin,
      GameManager gameManager,
      TeamCoordinator teamCoordinator,
      BorderCoordinator borderCoordinator,
      MatchCoordinator matchCoordinator,
      UiCoordinator uiCoordinator) {
    this.plugin = plugin;
    this.gameManager = gameManager;
    this.teamCoordinator = teamCoordinator;
    this.borderCoordinator = borderCoordinator;
    this.matchCoordinator = matchCoordinator;
    this.uiCoordinator = uiCoordinator;
  }

  @Override
  public boolean onCommand(
      CommandSender sender, Command command, String label, String[] arguments) {
    try {
      if (arguments.length == 1) {
        return switch (arguments[0].toLowerCase(Locale.ROOT)) {
          case "start" -> startGame(sender);
          case "stop" -> stopGame(sender);
          case "status" -> showStatus(sender);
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
      sendUsage(sender, label);
      return true;
    } catch (RuntimeException exception) {
      plugin.getLogger().log(
          Level.SEVERE, "Failed to execute /" + label + ' ' + String.join(" ", arguments), exception);
      sender.sendMessage(
          ChatColor.RED + "명령 처리 중 오류가 발생했습니다. 게임 상태는 안전하게 정리됩니다.");
      return true;
    }
  }

  @Override
  public List<String> onTabComplete(
      CommandSender sender, Command command, String alias, String[] arguments) {
    if (arguments.length == 1) {
      return matching(SUBCOMMANDS, arguments[0]);
    }
    if (arguments.length == 2 && arguments[0].equalsIgnoreCase("border")) {
      return matching(BORDER_SUBCOMMANDS, arguments[1]);
    }
    return List.of();
  }

  private boolean startGame(CommandSender sender) {
    if (!gameManager.startGame()) {
      sender.sendMessage(
          ChatColor.YELLOW + "이미 게임이 진행 중입니다. 현재 상태: " + gameManager.getState());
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
            + uiCoordinator.statusSummary());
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
            + uiCoordinator.statusSummary());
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
            + " <start|stop|status|border <status|next>>");
  }
}
