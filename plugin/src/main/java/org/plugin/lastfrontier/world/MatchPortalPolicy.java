package org.plugin.lastfrontier.world;

import java.util.Objects;
import org.plugin.lastfrontier.game.GameState;

/** Pure world/state rule used for portal creation and travel checks. */
public final class MatchPortalPolicy {

  private final String matchWorldName;

  public MatchPortalPolicy(String matchWorldName) {
    this.matchWorldName = Objects.requireNonNull(matchWorldName, "matchWorldName");
  }

  public boolean blocksCreation(GameState state, String worldName) {
    return state.isActive() && matchWorldName.equals(worldName);
  }

  public boolean blocksTravel(GameState state, String fromWorldName, String toWorldName) {
    return state.isActive()
        && (matchWorldName.equals(fromWorldName) || matchWorldName.equals(toWorldName));
  }
}
