package org.plugin.lastfrontier.participant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.UUID;
import org.junit.jupiter.api.Test;

class ParticipantRegistryTest {

  @Test
  void quitAndReconnectPreserveTeamAndState() {
    ParticipantRegistry registry = new ParticipantRegistry();
    UUID uniqueId = UUID.randomUUID();
    Participant participant = registry.registerInitial(uniqueId, "before", 3);
    participant.setState(ParticipantState.DOWNED);

    assertTrue(registry.markDisconnected(uniqueId));
    assertFalse(participant.isConnected());
    assertEquals(3, participant.getTeamId());
    assertEquals(ParticipantState.DOWNED, participant.getState());

    Participant reconnected = registry.reconnect(uniqueId, "after").orElseThrow();
    assertTrue(reconnected.isConnected());
    assertEquals("after", reconnected.getPlayerName());
    assertEquals(3, reconnected.getTeamId());
    assertEquals(ParticipantState.DOWNED, reconnected.getState());
  }

  @Test
  void lateJoinerIsASeparateSpectatorWithoutTeam() {
    Participant participant =
        new ParticipantRegistry().registerSpectator(UUID.randomUUID(), "spectator");

    assertEquals(ParticipantState.SPECTATING, participant.getState());
    assertNull(participant.getTeamId());
    assertTrue(participant.isConnected());
  }
}
