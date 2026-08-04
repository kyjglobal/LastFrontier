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
import org.plugin.lastfrontier.game.GameManager;
import org.plugin.lastfrontier.team.TeamCoordinator;

/** Handles administrator commands for the current battle royale game. */
public final class LastFrontierCommand implements CommandExecutor, TabCompleter {

  private static final List<String> SUBCOMMANDS = List.of("start", "stop", "status");

  private final LastFrontier plugin;
  private final GameManager gameManager;
  private final TeamCoordinator teamCoordinator;

  public LastFrontierCommand(
      LastFrontier plugin, GameManager gameManager, TeamCoordinator teamCoordinator) {
    this.plugin = plugin;
    this.gameManager = gameManager;
    this.teamCoordinator = teamCoordinator;
  }

  @Override
  public boolean onCommand(
      CommandSender sender, Command command, String label, String[] arguments) {
    if (arguments.length != 1) {
      sendUsage(sender, label);
      return true;
    }

    try {
      return switch (arguments[0].toLowerCase(Locale.ROOT)) {
        case "start" -> startGame(sender);
        case "stop" -> stopGame(sender);
        case "status" -> showStatus(sender);
        default -> {
          sendUsage(sender, label);
          yield true;
        }
      };
    } catch (RuntimeException exception) {
      plugin.getLogger().log(
          Level.SEVERE, "Failed to execute /" + label + ' ' + arguments[0], exception);
      sender.sendMessage(
          ChatColor.RED + "명령 처리 중 오류가 발생했습니다. 게임 상태는 안전하게 정리했습니다.");
      return true;
    }
  }

  @Override
  public List<String> onTabComplete(
      CommandSender sender, Command command, String alias, String[] arguments) {
    if (arguments.length != 1) {
      return List.of();
    }

    String prefix = arguments[0].toLowerCase(Locale.ROOT);
    List<String> matches = new ArrayList<>();
    for (String subcommand : SUBCOMMANDS) {
      if (subcommand.startsWith(prefix)) {
        matches.add(subcommand);
      }
    }
    return matches;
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
            + teamCoordinator.rosterSummary());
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
            + teamCoordinator.rosterSummary());
    return true;
  }

  private void sendUsage(CommandSender sender, String label) {
    sender.sendMessage(ChatColor.YELLOW + "사용법: /" + label + " <start|stop|status>");
  }
}
