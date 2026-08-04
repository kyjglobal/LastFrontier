package org.plugin.lastfrontier.message;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.bukkit.ChatColor;
import org.junit.jupiter.api.Test;

class GameAnnouncementFormatterTest {

  @Test
  void formatsSupplyAnnouncementWithHorizontalCoordinates() {
    String message = GameAnnouncementFormatter.supplySpawned(1188, -978);

    assertEquals(
        "( LastFrontier ) ( 1188, -978 ) 에 보급이 소환되었습니다!",
        ChatColor.stripColor(message));
    assertEquals(
        ChatColor.RED
            + "( LastFrontier ) "
            + ChatColor.WHITE
            + "( 1188, -978 )"
            + ChatColor.WHITE
            + " 에 보급이 소환되었습니다!",
        message);
  }

  @Test
  void formatsBorderShrinkAnnouncementWithoutCompassText() {
    String message = GameAnnouncementFormatter.borderShrinking();

    assertEquals("( LastFrontier ) 자기장이 줄어듭니다!", ChatColor.stripColor(message));
    assertEquals(
        ChatColor.RED
            + "( LastFrontier ) "
            + ChatColor.WHITE
            + "자기장이 줄어듭니다!",
        message);
  }
}
