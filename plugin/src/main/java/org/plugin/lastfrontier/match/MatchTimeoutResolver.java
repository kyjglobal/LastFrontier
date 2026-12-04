package org.plugin.lastfrontier.match;

import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.plugin.lastfrontier.participant.Participant;
import org.plugin.lastfrontier.participant.ParticipantState;

/** Resolves a hard time limit without using combat statistics as a victory condition. */
public final class MatchTimeoutResolver {

  private static final double EPSILON = 1.0E-6;

  public MatchOutcome resolve(
      Collection<Participant> participants, Map<UUID, Double> remainingHealthRatios) {
    Map<Integer, TeamScore> scores = new LinkedHashMap<>();
    Map<Integer, Integer> activeByTeam = new LinkedHashMap<>();
    for (Participant participant : participants) {
      Integer teamId = participant.getTeamId();
      if (teamId == null || !participant.isConnected() || !isActive(participant.getState())) {
        continue;
      }
      activeByTeam.merge(teamId, 1, Integer::sum);
      TeamScore score = scores.computeIfAbsent(teamId, ignored -> new TeamScore());
      score.active++;
      if (participant.getState() == ParticipantState.ALIVE) {
        score.standing++;
      }
      score.healthRatio +=
          Math.max(0.0, Math.min(1.0, remainingHealthRatios.getOrDefault(participant.getUniqueId(), 0.0)));
    }
    if (scores.isEmpty()) {
      return MatchOutcome.draw(activeByTeam);
    }
    List<Map.Entry<Integer, TeamScore>> ordered =
        scores.entrySet().stream()
            .sorted(Map.Entry.<Integer, TeamScore>comparingByValue(TEAM_SCORE_COMPARATOR).reversed())
            .toList();
    if (ordered.size() == 1 || !tied(ordered.get(0).getValue(), ordered.get(1).getValue())) {
      return MatchOutcome.victory(ordered.get(0).getKey(), activeByTeam);
    }
    return MatchOutcome.draw(activeByTeam);
  }

  private boolean isActive(ParticipantState state) {
    return state == ParticipantState.ALIVE || state == ParticipantState.DOWNED;
  }

  private boolean tied(TeamScore left, TeamScore right) {
    return left.standing == right.standing
        && left.active == right.active
        && Math.abs(left.healthRatio - right.healthRatio) <= EPSILON;
  }

  private static final Comparator<TeamScore> TEAM_SCORE_COMPARATOR =
      Comparator.comparingInt((TeamScore score) -> score.standing)
          .thenComparingInt(score -> score.active)
          .thenComparingDouble(score -> score.healthRatio);

  private static final class TeamScore {
    private int standing;
    private int active;
    private double healthRatio;
  }
}
