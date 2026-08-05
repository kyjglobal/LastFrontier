package org.plugin.lastfrontier.statistics;

import java.util.List;

/** Team-grouped combat result derived from player records. */
public record TeamMatchStatistics(
    int teamId,
    List<PlayerMatchStatistics> players,
    double damageDealt,
    int eliminations,
    int downs) {

  public TeamMatchStatistics {
    players = List.copyOf(players);
  }
}
