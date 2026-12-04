package org.plugin.lastfrontier.lobby;

import java.util.Objects;
import java.util.UUID;

/** Immutable player identity included in a locked match plan. */
public record MatchEntrant(UUID uniqueId, String playerName) {

  public MatchEntrant {
    Objects.requireNonNull(uniqueId, "uniqueId");
    Objects.requireNonNull(playerName, "playerName");
  }
}
