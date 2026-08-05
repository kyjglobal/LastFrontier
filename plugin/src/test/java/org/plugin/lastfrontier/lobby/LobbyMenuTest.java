package org.plugin.lastfrontier.lobby;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.List;
import org.junit.jupiter.api.Test;

class LobbyMenuTest {

  @Test
  void centersSmallTeamCountsInTheFirstRow() {
    assertEquals(List.of(3, 4), LobbyMenu.teamSlots(2));
    assertEquals(List.of(2, 3, 4, 5), LobbyMenu.teamSlots(4));
  }

  @Test
  void sixteenTeamsFitInTheFirstTwoRowsWithoutControlSlots() {
    List<Integer> slots = LobbyMenu.teamSlots(16);

    assertEquals(16, slots.size());
    assertEquals(16, new HashSet<>(slots).size());
    assertTrue(slots.stream().allMatch(slot -> slot >= 0 && slot < 18));
  }
}
