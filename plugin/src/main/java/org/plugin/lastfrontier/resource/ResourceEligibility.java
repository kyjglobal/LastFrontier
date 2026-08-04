package org.plugin.lastfrontier.resource;

import org.plugin.lastfrontier.game.GameState;
import org.plugin.lastfrontier.participant.ParticipantState;

/** Shared gate that prevents game-specific resource rules from leaking outside a match. */
public final class ResourceEligibility {

  private ResourceEligibility() {}

  public static boolean canUseCustomDrops(GameState gameState, ParticipantState participantState) {
    return gameState == GameState.RUNNING
        && (participantState == ParticipantState.ALIVE
            || participantState == ParticipantState.DOWNED);
  }
}
