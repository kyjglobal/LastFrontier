package org.plugin.lastfrontier.resource;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.bukkit.ChatColor;
import org.junit.jupiter.api.Test;

class SupplyCoordinatorTest {

  @Test
  void formatsPhotoStyleSupplyAnnouncementWithHorizontalCoordinates() {
    String message = SupplyCoordinator.formatAnnouncement(301, -648);

    assertEquals(
        "|< 배틀로얄 >| < 301, -648 > 에 보급이 소환되었습니다!",
        ChatColor.stripColor(message));
    assertEquals(
        ChatColor.RED
            + "|< 배틀로얄 >| "
            + ChatColor.WHITE
            + "< 301, -648 >"
            + ChatColor.GRAY
            + " 에 보급이 소환되었습니다!",
        message);
  }
}
