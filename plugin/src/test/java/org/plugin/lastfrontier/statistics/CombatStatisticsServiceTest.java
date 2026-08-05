package org.plugin.lastfrontier.statistics;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.plugin.lastfrontier.match.MatchOutcome;
import org.plugin.lastfrontier.participant.Participant;
import org.plugin.lastfrontier.participant.ParticipantState;

class CombatStatisticsServiceTest {

  private CombatStatisticsService service;
  private Participant attacker;
  private Participant teammate;
  private Participant enemy;

  @BeforeEach
  void setUp() {
    service =
        new CombatStatisticsService(
            Clock.fixed(Instant.parse("2026-08-05T00:00:00Z"), ZoneOffset.UTC));
    attacker = participant("attacker", 1);
    teammate = participant("teammate", 1);
    enemy = participant("enemy", 2);
    service.prepare(List.of(attacker, teammate, enemy));
  }

  @Test
  void recordsOnlyEnemyDamage() {
    assertTrue(service.recordDamage(attacker.getUniqueId(), enemy.getUniqueId(), 7.5));
    assertFalse(service.recordDamage(attacker.getUniqueId(), teammate.getUniqueId(), 10.0));
    assertFalse(service.recordDamage(attacker.getUniqueId(), attacker.getUniqueId(), 10.0));

    PlayerMatchStatistics result = finish().teams().get(0).players().get(0);
    assertEquals(7.5, result.damageDealt());
  }

  @Test
  void repeatedDownsCountButOneEliminationCannotBeCreditedTwice() {
    assertTrue(service.recordDown(attacker.getUniqueId(), enemy.getUniqueId()));
    assertTrue(service.recordDown(attacker.getUniqueId(), enemy.getUniqueId()));
    assertTrue(service.recordElimination(attacker.getUniqueId(), enemy.getUniqueId()));
    assertFalse(service.recordElimination(attacker.getUniqueId(), enemy.getUniqueId()));

    PlayerMatchStatistics result = finish().teams().get(0).players().get(0);
    assertEquals(2, result.downs());
    assertEquals(1, result.eliminations());
  }

  @Test
  void snapshotGroupsAndTotalsPlayersByTeam() {
    service.recordDamage(attacker.getUniqueId(), enemy.getUniqueId(), 8.0);
    service.recordDamage(teammate.getUniqueId(), enemy.getUniqueId(), 2.5);
    service.recordDown(attacker.getUniqueId(), enemy.getUniqueId());

    MatchStatisticsSnapshot snapshot = finish();

    assertEquals(Instant.parse("2026-08-05T00:00:00Z"), snapshot.completedAt());
    assertEquals(2, snapshot.teams().size());
    assertEquals(10.5, snapshot.teams().get(0).damageDealt());
    assertEquals(1, snapshot.teams().get(0).downs());
  }

  private MatchStatisticsSnapshot finish() {
    return service.finish(MatchOutcome.victory(1, Map.of(1, 2)));
  }

  private Participant participant(String name, int teamId) {
    return new Participant(UUID.randomUUID(), name, ParticipantState.ALIVE, teamId, true);
  }
}
