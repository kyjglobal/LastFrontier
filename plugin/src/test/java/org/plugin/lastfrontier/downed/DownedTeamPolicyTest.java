package org.plugin.lastfrontier.downed;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.plugin.lastfrontier.participant.Participant;
import org.plugin.lastfrontier.participant.ParticipantRegistry;
import org.plugin.lastfrontier.participant.ParticipantState;

class DownedTeamPolicyTest {

  @Test
  void soloParticipantCannotEnterDownedState() {
    ParticipantRegistry participants = new ParticipantRegistry();
    Participant solo = participants.registerInitial(UUID.randomUUID(), "solo", 1);

    assertFalse(DownedTeamPolicy.hasOtherStandingTeammate(participants.all(), solo));
  }

  @Test
  void standingTeammateAllowsDownedStateButAnotherDownedTeammateDoesNot() {
    ParticipantRegistry participants = new ParticipantRegistry();
    Participant target = participants.registerInitial(UUID.randomUUID(), "target", 1);
    Participant teammate = participants.registerInitial(UUID.randomUUID(), "teammate", 1);

    assertTrue(DownedTeamPolicy.hasOtherStandingTeammate(participants.all(), target));

    teammate.setState(ParticipantState.DOWNED);
    assertFalse(DownedTeamPolicy.hasOtherStandingTeammate(participants.all(), target));
    assertEquals(
        List.of(target.getUniqueId(), teammate.getUniqueId()),
        DownedTeamPolicy.activeTeamMembers(participants.all(), 1));
  }
}
