package org.plugin.lastfrontier.statistics;

import java.time.Instant;
import java.util.List;
import org.plugin.lastfrontier.match.MatchOutcome;

/** Frozen result retained in the lobby until the next completed match. */
public record MatchStatisticsSnapshot(
    MatchOutcome outcome, Instant completedAt, List<TeamMatchStatistics> teams) {

  public MatchStatisticsSnapshot {
    teams = List.copyOf(teams);
  }
}
