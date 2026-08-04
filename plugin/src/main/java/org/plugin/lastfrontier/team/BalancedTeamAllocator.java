package org.plugin.lastfrontier.team;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Random;

/** Shuffles players and assigns them round-robin so team sizes differ by at most one. */
public final class BalancedTeamAllocator {

  public <T> Map<Integer, List<T>> allocate(List<T> participants, int teamCount, Random random) {
    Objects.requireNonNull(participants, "participants");
    Objects.requireNonNull(random, "random");
    if (teamCount <= 0) {
      throw new IllegalArgumentException("teamCount must be positive");
    }

    List<T> shuffled = new ArrayList<>(participants);
    Collections.shuffle(shuffled, random);

    Map<Integer, List<T>> teams = new LinkedHashMap<>();
    for (int teamId = 1; teamId <= teamCount; teamId++) {
      teams.put(teamId, new ArrayList<>());
    }
    for (int index = 0; index < shuffled.size(); index++) {
      teams.get(index % teamCount + 1).add(shuffled.get(index));
    }
    return teams;
  }
}
