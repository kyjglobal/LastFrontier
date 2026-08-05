package org.plugin.lastfrontier.match;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.plugin.lastfrontier.participant.Participant;
import org.plugin.lastfrontier.participant.ParticipantState;

class MatchTimeoutResolverTest {

  private final MatchTimeoutResolver resolver = new MatchTimeoutResolver();

  @Test
  void standingPlayersTakePriorityOverDownedPlayers() {
    Participant standing = participant("standing", 1, ParticipantState.ALIVE);
    Participant downed = participant("downed", 2, ParticipantState.DOWNED);

    MatchOutcome outcome =
        resolver.resolve(List.of(standing, downed), Map.of(standing.getUniqueId(), 0.1, downed.getUniqueId(), 1.0));

    assertEquals(MatchOutcomeType.VICTORY, outcome.type());
    assertEquals(1, outcome.winningTeamId());
  }

  @Test
  void activeTeamSizeThenHealthBreakTies() {
    Participant first = participant("first", 1, ParticipantState.ALIVE);
    Participant second = participant("second", 1, ParticipantState.DOWNED);
    Participant enemy = participant("enemy", 2, ParticipantState.ALIVE);

    MatchOutcome outcome =
        resolver.resolve(
            List.of(first, second, enemy),
            Map.of(first.getUniqueId(), 0.1, second.getUniqueId(), 0.1, enemy.getUniqueId(), 1.0));

    assertEquals(1, outcome.winningTeamId());
  }

  @Test
  void exactTieProducesDraw() {
    Participant first = participant("first", 1, ParticipantState.ALIVE);
    Participant second = participant("second", 2, ParticipantState.ALIVE);

    MatchOutcome outcome =
        resolver.resolve(
            List.of(first, second),
            Map.of(first.getUniqueId(), 0.5, second.getUniqueId(), 0.5));

    assertEquals(MatchOutcomeType.DRAW, outcome.type());
  }

  private Participant participant(String name, int teamId, ParticipantState state) {
    return new Participant(UUID.randomUUID(), name, state, teamId, true);
  }
}
