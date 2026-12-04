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

  @Test
  void formatsCompassUpdateAnnouncementsWithSelectedTarget() {
    String borderMessage = GameAnnouncementFormatter.compassUpdated("자기장");
    String supplyMessage = GameAnnouncementFormatter.compassUpdated("보급상자");

    assertEquals(
        "( LastFrontier ) 나침반이 업데이트 되었습니다 (자기장)",
        ChatColor.stripColor(borderMessage));
    assertEquals(
        ChatColor.RED
            + "( LastFrontier ) "
            + ChatColor.WHITE
            + "나침반이 업데이트 되었습니다 (자기장)",
        borderMessage);
    assertEquals(
        "( LastFrontier ) 나침반이 업데이트 되었습니다 (보급상자)",
        ChatColor.stripColor(supplyMessage));
  }

  @Test
  void formatsCompassSupplyUnavailableMessage() {
    assertEquals(
        "( LastFrontier ) 추적할 보급상자가 없습니다!",
        ChatColor.stripColor(GameAnnouncementFormatter.compassSupplyUnavailable()));
  }

  @Test
  void formatsLobbyReturnCountdown() {
    String message = GameAnnouncementFormatter.lobbyReturnCountdown(10);

    assertEquals(
        "( LastFrontier ) 10초 후 로비로 돌아갑니다.",
        ChatColor.stripColor(message));
    assertEquals(
        ChatColor.RED
            + "( LastFrontier ) "
            + ChatColor.WHITE
            + "10초 후 로비로 돌아갑니다.",
        message);
  }
}
