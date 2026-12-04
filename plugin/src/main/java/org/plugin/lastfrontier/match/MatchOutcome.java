package org.plugin.lastfrontier.match;

import java.util.LinkedHashMap;
import java.util.Map;

/** Immutable result of the current team-survival calculation. */
public record MatchOutcome(
    MatchOutcomeType type, Integer winningTeamId, Map<Integer, Integer> aliveByTeam) {

  public MatchOutcome {
    if (type == null) {
      throw new IllegalArgumentException("type must not be null");
    }
    aliveByTeam = Map.copyOf(new LinkedHashMap<>(aliveByTeam));
    if (type == MatchOutcomeType.VICTORY && winningTeamId == null) {
      throw new IllegalArgumentException("A victory requires a winning team");
    }
    if (type != MatchOutcomeType.VICTORY && winningTeamId != null) {
      throw new IllegalArgumentException("Only a victory can have a winning team");
    }
  }

  public static MatchOutcome inProgress(Map<Integer, Integer> aliveByTeam) {
    return new MatchOutcome(MatchOutcomeType.IN_PROGRESS, null, aliveByTeam);
  }

  public static MatchOutcome victory(int teamId, Map<Integer, Integer> aliveByTeam) {
    return new MatchOutcome(MatchOutcomeType.VICTORY, teamId, aliveByTeam);
  }

  public static MatchOutcome draw(Map<Integer, Integer> aliveByTeam) {
    return new MatchOutcome(MatchOutcomeType.DRAW, null, aliveByTeam);
  }

  public boolean isTerminal() {
    return type != MatchOutcomeType.IN_PROGRESS;
  }

  public int aliveParticipantCount() {
    return aliveByTeam.values().stream().mapToInt(Integer::intValue).sum();
  }
}
