package org.plugin.lastfrontier.lobby;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class LobbySessionServiceTest {

  @Test
  void directSelectionBuildsFourVersusFour() {
    LobbySessionService service = new LobbySessionService(2);
    List<UUID> players = addPlayers(service, 8);
    for (int index = 0; index < players.size(); index++) {
      assertNull(service.selectTeam(players.get(index), index < 4 ? 1 : 2));
      assertNull(service.toggleReady(players.get(index)));
    }

    assertTrue(service.validate(true).allowed());
    MatchPlan plan = service.buildPlan(new Random(1));

    assertEquals(4, teamSize(plan, 1));
    assertEquals(4, teamSize(plan, 2));
  }

  @Test
  void randomSelectionBuildsTwoVersusTwoVersusTwo() {
    LobbySessionService service = new LobbySessionService(3);
    List<UUID> players = addPlayers(service, 6);
    service.setAssignmentMode(TeamAssignmentMode.RANDOM);
    for (UUID player : players) {
      assertNull(service.toggleReady(player));
    }

    MatchPlan plan = service.buildPlan(new Random(42));

    assertEquals(2, teamSize(plan, 1));
    assertEquals(2, teamSize(plan, 2));
    assertEquals(2, teamSize(plan, 3));
  }

  @Test
  void unevenRandomRosterDiffersByAtMostOne() {
    LobbySessionService service = new LobbySessionService(3);
    addPlayers(service, 7);
    service.setAssignmentMode(TeamAssignmentMode.RANDOM);

    MatchPlan plan = service.buildPlan(new Random(7));

    assertEquals(List.of(3, 2, 2), sortedSizes(plan));
  }

  @Test
  void rosterOrSettingsChangesResetReadyState() {
    LobbySessionService service = new LobbySessionService(1);
    UUID first = addPlayers(service, 1).get(0);
    assertNull(service.selectTeam(first, 1));
    assertNull(service.toggleReady(first));
    assertEquals(1, service.readyCount());

    service.join(UUID.randomUUID(), "late");
    assertEquals(0, service.readyCount());
    service.setAssignmentMode(TeamAssignmentMode.RANDOM);
    assertEquals(0, service.readyCount());
  }

  @Test
  void directModeRejectsOverCapacityTeam() {
    LobbySessionService service = new LobbySessionService(2);
    List<UUID> players = addPlayers(service, 4);
    assertNull(service.selectTeam(players.get(0), 1));
    assertNull(service.selectTeam(players.get(1), 1));

    assertFalse(service.selectTeam(players.get(2), 1) == null);
  }

  private List<UUID> addPlayers(LobbySessionService service, int count) {
    List<UUID> result = new ArrayList<>();
    for (int index = 0; index < count; index++) {
      UUID uniqueId = new UUID(0L, index + 1L);
      service.join(uniqueId, "player-" + index);
      result.add(uniqueId);
    }
    return result;
  }

  private int teamSize(MatchPlan plan, int teamId) {
    return (int) plan.teamAssignments().values().stream().filter(value -> value == teamId).count();
  }

  private List<Integer> sortedSizes(MatchPlan plan) {
    Map<Integer, Integer> sizes = new HashMap<>();
    for (int teamId : plan.teamAssignments().values()) {
      sizes.merge(teamId, 1, Integer::sum);
    }
    List<Integer> result = new ArrayList<>(sizes.values());
    result.sort(java.util.Comparator.reverseOrder());
    return result;
  }
}
