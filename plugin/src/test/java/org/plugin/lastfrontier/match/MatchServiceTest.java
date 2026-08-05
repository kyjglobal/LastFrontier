package org.plugin.lastfrontier.match;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.UUID;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.plugin.lastfrontier.participant.Participant;
import org.plugin.lastfrontier.participant.ParticipantRegistry;
import org.plugin.lastfrontier.participant.ParticipantState;

class MatchServiceTest {

  private ParticipantRegistry participants;
  private MatchService service;

  @BeforeEach
  void setUp() {
    participants = new ParticipantRegistry();
    service = new MatchService(participants);
  }

  @Test
  void eliminatingOneTeammateKeepsMatchRunning() {
    UUID first = register("first", 1);
    register("second", 1);
    register("enemy", 2);
    service.start();

    EliminationResult result = service.eliminate(first);

    assertTrue(result.changed());
    assertEquals(MatchOutcomeType.IN_PROGRESS, result.outcome().type());
    assertEquals(1, result.outcome().aliveByTeam().get(1));
    assertEquals(1, result.outcome().aliveByTeam().get(2));
  }

  @Test
  void wipingTeamDeclaresLastTeamVictorious() {
    UUID loser = register("loser", 1);
    register("winner-a", 2);
    register("winner-b", 2);
    service.start();

    MatchOutcome outcome = service.eliminate(loser).outcome();

    assertEquals(MatchOutcomeType.VICTORY, outcome.type());
    assertEquals(2, outcome.winningTeamId());
    assertEquals(2, outcome.aliveParticipantCount());
  }

  @Test
  void duplicateEliminationDoesNotChangeTerminalResult() {
    UUID loser = register("loser", 1);
    register("winner", 2);
    service.start();

    EliminationResult first = service.eliminate(loser);
    EliminationResult duplicate = service.eliminate(loser);

    assertTrue(first.changed());
    assertFalse(duplicate.changed());
    assertEquals(first.outcome(), duplicate.outcome());
  }

  @Test
  void spectatorWithoutTeamIsIgnored() {
    UUID loser = register("loser", 1);
    register("winner", 2);
    participants.registerSpectator(UUID.randomUUID(), "spectator");
    service.start();

    MatchOutcome outcome = service.eliminate(loser).outcome();

    assertEquals(MatchOutcomeType.VICTORY, outcome.type());
    assertEquals(2, outcome.winningTeamId());
  }

  @Test
  void eliminatingOnlyParticipantProducesDraw() {
    UUID only = register("only", 1);
    service.start();

    MatchOutcome outcome = service.eliminate(only).outcome();

    assertEquals(MatchOutcomeType.DRAW, outcome.type());
    assertEquals(0, outcome.aliveParticipantCount());
  }

  @Test
  void downedAndDisconnectedParticipantsStillCountAsAlive() {
    UUID loser = register("loser", 1);
    Participant downed = participants.registerInitial(UUID.randomUUID(), "downed", 2);
    downed.setState(ParticipantState.DOWNED);
    participants.markDisconnected(downed.getUniqueId());
    service.start();

    MatchOutcome outcome = service.eliminate(loser).outcome();

    assertEquals(MatchOutcomeType.VICTORY, outcome.type());
    assertEquals(2, outcome.winningTeamId());
  }

  @Test
  void startingEmptyMatchDoesNotImmediatelyEndIt() {
    service.start();

    assertEquals(MatchOutcomeType.IN_PROGRESS, service.getOutcome().type());
  }

  @Test
  void hardLimitCanForceOneTerminalOutcomeOnly() {
    register("first", 1);
    register("second", 2);
    service.start();

    MatchOutcome victory = MatchOutcome.victory(1, java.util.Map.of(1, 1, 2, 1));

    assertTrue(service.forceOutcome(victory));
    assertFalse(service.forceOutcome(MatchOutcome.draw(java.util.Map.of())));
    assertEquals(victory, service.getOutcome());
  }

  @Test
  void eliminatingAnEntireDownedTeamCalculatesOutcomeOnceAfterTheBatch() {
    Participant first = participants.registerInitial(UUID.randomUUID(), "first", 1);
    Participant second = participants.registerInitial(UUID.randomUUID(), "second", 1);
    first.setState(ParticipantState.DOWNED);
    second.setState(ParticipantState.DOWNED);
    register("winner", 2);
    service.start();

    EliminationBatchResult result =
        service.eliminateAll(List.of(first.getUniqueId(), second.getUniqueId()));

    assertEquals(List.of(first.getUniqueId(), second.getUniqueId()), result.eliminatedIds());
    assertEquals(MatchOutcomeType.VICTORY, result.outcome().type());
    assertEquals(2, result.outcome().winningTeamId());
    assertEquals(ParticipantState.ELIMINATED, first.getState());
    assertEquals(ParticipantState.ELIMINATED, second.getState());
  }

  private UUID register(String name, int teamId) {
    UUID uniqueId = UUID.randomUUID();
    participants.registerInitial(uniqueId, name, teamId);
    return uniqueId;
  }
}
