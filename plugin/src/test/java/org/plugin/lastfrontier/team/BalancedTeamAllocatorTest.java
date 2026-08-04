package org.plugin.lastfrontier.team;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.stream.IntStream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.api.Test;

class BalancedTeamAllocatorTest {

  private final BalancedTeamAllocator allocator = new BalancedTeamAllocator();

  @ParameterizedTest
  @CsvSource({"10,2", "11,3", "4,4", "2,5", "0,3", "1,1", "1,16"})
  void allocationIsCompleteUniqueAndBalanced(int participantCount, int teamCount) {
    List<Integer> participants =
        IntStream.range(0, participantCount).boxed().toList();

    Map<Integer, List<Integer>> teams =
        allocator.allocate(participants, teamCount, new Random(20260804L));

    assertEquals(teamCount, teams.size());
    List<Integer> assigned = teams.values().stream().flatMap(List::stream).toList();
    assertEquals(participantCount, assigned.size());
    assertEquals(new HashSet<>(participants), new HashSet<>(assigned));
    assertEquals(assigned.size(), new HashSet<>(assigned).size());

    int smallest = teams.values().stream().mapToInt(List::size).min().orElse(0);
    int largest = teams.values().stream().mapToInt(List::size).max().orElse(0);
    assertTrue(largest - smallest <= 1);
  }

  @Test
  void sameSeedProducesSameAllocation() {
    List<String> participants = new ArrayList<>(Set.of("a", "b", "c", "d", "e"));

    assertEquals(
        allocator.allocate(participants, 3, new Random(42L)),
        allocator.allocate(participants, 3, new Random(42L)));
  }

  @Test
  void zeroTeamsIsRejected() {
    assertThrows(
        IllegalArgumentException.class,
        () -> allocator.allocate(List.of("player"), 0, new Random(1L)));
  }
}
