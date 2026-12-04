package org.plugin.lastfrontier.resource;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.plugin.lastfrontier.game.GameState;
import org.plugin.lastfrontier.participant.ParticipantState;

class ResourceEligibilityTest {

  @Test
  void onlyLivingParticipantsInRunningGameUseCustomDrops() {
    assertTrue(ResourceEligibility.canUseCustomDrops(GameState.RUNNING, ParticipantState.ALIVE));
    assertFalse(ResourceEligibility.canUseCustomDrops(GameState.RUNNING, ParticipantState.DOWNED));
    assertFalse(ResourceEligibility.canUseCustomDrops(GameState.IDLE, ParticipantState.ALIVE));
    assertFalse(
        ResourceEligibility.canUseCustomDrops(GameState.RUNNING, ParticipantState.ELIMINATED));
    assertFalse(
        ResourceEligibility.canUseCustomDrops(GameState.RUNNING, ParticipantState.SPECTATING));
    assertFalse(ResourceEligibility.canUseCustomDrops(GameState.RUNNING, null));
  }
}
