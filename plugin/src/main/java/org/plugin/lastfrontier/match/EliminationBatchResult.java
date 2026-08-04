package org.plugin.lastfrontier.match;

import java.util.List;
import java.util.UUID;

/** Participants changed by one atomic elimination batch and the resulting outcome. */
public record EliminationBatchResult(List<UUID> eliminatedIds, MatchOutcome outcome) {

  public EliminationBatchResult {
    eliminatedIds = List.copyOf(eliminatedIds);
  }

  public boolean changed() {
    return !eliminatedIds.isEmpty();
  }
}
