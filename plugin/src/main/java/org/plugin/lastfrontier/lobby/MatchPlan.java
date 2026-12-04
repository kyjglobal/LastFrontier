package org.plugin.lastfrontier.lobby;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/** Locked participant roster and balanced team assignments consumed by one match. */
public record MatchPlan(
    List<MatchEntrant> entrants,
    int teamCount,
    TeamAssignmentMode assignmentMode,
    Map<UUID, Integer> teamAssignments) {

  public MatchPlan {
    Objects.requireNonNull(entrants, "entrants");
    Objects.requireNonNull(assignmentMode, "assignmentMode");
    Objects.requireNonNull(teamAssignments, "teamAssignments");
    entrants = List.copyOf(entrants);
    teamAssignments = Map.copyOf(new LinkedHashMap<>(teamAssignments));
    if (entrants.isEmpty()) {
      throw new IllegalArgumentException("match plan must contain at least one entrant");
    }
    if (teamCount < 1 || teamCount > 16 || teamCount > entrants.size()) {
      throw new IllegalArgumentException("teamCount must be between 1 and entrant count, up to 16");
    }
    Set<UUID> entrantIds =
        entrants.stream().map(MatchEntrant::uniqueId).collect(Collectors.toUnmodifiableSet());
    if (entrantIds.size() != entrants.size() || !teamAssignments.keySet().equals(entrantIds)) {
      throw new IllegalArgumentException("every entrant must have exactly one team assignment");
    }
    for (int teamId : teamAssignments.values()) {
      if (teamId < 1 || teamId > teamCount) {
        throw new IllegalArgumentException("team assignment is outside the selected team count");
      }
    }
  }
}
