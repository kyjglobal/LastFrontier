package org.plugin.lastfrontier.message;

import org.bukkit.ChatColor;

/** Shared photo-style chat announcements for major game events. */
public final class GameAnnouncementFormatter {

  private static final String PREFIX = ChatColor.RED + "( LastFrontier ) ";

  private GameAnnouncementFormatter() {}

  public static String supplySpawned(int x, int z) {
    return PREFIX
        + ChatColor.WHITE
        + "( "
        + x
        + ", "
        + z
        + " )"
        + ChatColor.WHITE
        + " 에 보급이 소환되었습니다!";
  }

  public static String borderShrinking() {
    return PREFIX + ChatColor.WHITE + "자기장이 줄어듭니다!";
  }
}
