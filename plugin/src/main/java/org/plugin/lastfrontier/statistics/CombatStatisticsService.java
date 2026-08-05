package org.plugin.lastfrontier.statistics;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.HashSet;
import java.util.Set;
import org.plugin.lastfrontier.match.MatchOutcome;
import org.plugin.lastfrontier.participant.Participant;

/** In-memory O(1) combat counters with one immutable last-match snapshot. */
public final class CombatStatisticsService {

  private final Clock clock;
  private final Map<UUID, MutablePlayerStatistics> active = new LinkedHashMap<>();
  private final Set<UUID> eliminatedTargets = new HashSet<>();
  private MatchStatisticsSnapshot lastResult;
  private boolean prepared;

  public CombatStatisticsService() {
    this(Clock.systemUTC());
  }

  CombatStatisticsService(Clock clock) {
    this.clock = clock;
  }

  public void prepare(Collection<Participant> participants) {
    if (prepared) {
      throw new IllegalStateException("Combat statistics are already prepared");
    }
    active.clear();
    eliminatedTargets.clear();
    for (Participant participant : participants) {
      if (participant.getTeamId() != null) {
        active.put(
            participant.getUniqueId(),
            new MutablePlayerStatistics(
                participant.getUniqueId(), participant.getPlayerName(), participant.getTeamId()));
      }
    }
    prepared = true;
  }

  public boolean recordDamage(UUID attackerId, UUID targetId, double actualDamage) {
    if (!prepared
        || attackerId == null
        || targetId == null
        || attackerId.equals(targetId)
        || !Double.isFinite(actualDamage)
        || actualDamage <= 0.0) {
      return false;
    }
    MutablePlayerStatistics attacker = active.get(attackerId);
    MutablePlayerStatistics target = active.get(targetId);
    if (attacker == null || target == null || attacker.teamId == target.teamId) {
      return false;
    }
    attacker.damageDealt += actualDamage;
    return true;
  }

  public boolean recordDown(UUID attackerId, UUID targetId) {
    MutablePlayerStatistics attacker = eligibleEnemy(attackerId, targetId);
    if (attacker == null) {
      return false;
    }
    attacker.downs++;
    return true;
  }

  public boolean recordElimination(UUID attackerId, UUID targetId) {
    if (!prepared || targetId == null || !active.containsKey(targetId) || !eliminatedTargets.add(targetId)) {
      return false;
    }
    MutablePlayerStatistics attacker = eligibleEnemy(attackerId, targetId);
    if (attacker == null) {
      return false;
    }
    attacker.eliminations++;
    return true;
  }

  public MatchStatisticsSnapshot finish(MatchOutcome outcome) {
    if (!prepared) {
      throw new IllegalStateException("Combat statistics are not prepared");
    }
    Map<Integer, List<PlayerMatchStatistics>> playersByTeam = new LinkedHashMap<>();
    for (MutablePlayerStatistics value : active.values()) {
      playersByTeam.computeIfAbsent(value.teamId, ignored -> new ArrayList<>()).add(value.freeze());
    }
    List<TeamMatchStatistics> teams = new ArrayList<>();
    for (Map.Entry<Integer, List<PlayerMatchStatistics>> entry : playersByTeam.entrySet()) {
      List<PlayerMatchStatistics> players =
          entry.getValue().stream()
              .sorted(
                  Comparator.comparingInt(PlayerMatchStatistics::eliminations)
                      .thenComparingDouble(PlayerMatchStatistics::damageDealt)
                      .thenComparingInt(PlayerMatchStatistics::downs)
                      .reversed()
                      .thenComparing(PlayerMatchStatistics::playerName))
              .toList();
      teams.add(
          new TeamMatchStatistics(
              entry.getKey(),
              players,
              players.stream().mapToDouble(PlayerMatchStatistics::damageDealt).sum(),
              players.stream().mapToInt(PlayerMatchStatistics::eliminations).sum(),
              players.stream().mapToInt(PlayerMatchStatistics::downs).sum()));
    }
    teams.sort(Comparator.comparingInt(TeamMatchStatistics::teamId));
    lastResult = new MatchStatisticsSnapshot(outcome, Instant.now(clock), teams);
    return lastResult;
  }

  public Optional<MatchStatisticsSnapshot> lastResult() {
    return Optional.ofNullable(lastResult);
  }

  public void resetActive() {
    active.clear();
    eliminatedTargets.clear();
    prepared = false;
  }

  public boolean isPrepared() {
    return prepared;
  }

  private MutablePlayerStatistics eligibleEnemy(UUID attackerId, UUID targetId) {
    if (!prepared || attackerId == null || targetId == null || attackerId.equals(targetId)) {
      return null;
    }
    MutablePlayerStatistics attacker = active.get(attackerId);
    MutablePlayerStatistics target = active.get(targetId);
    if (attacker == null || target == null || attacker.teamId == target.teamId) {
      return null;
    }
    return attacker;
  }

  private static final class MutablePlayerStatistics {
    private final UUID playerId;
    private final String playerName;
    private final int teamId;
    private double damageDealt;
    private int eliminations;
    private int downs;

    private MutablePlayerStatistics(UUID playerId, String playerName, int teamId) {
      this.playerId = playerId;
      this.playerName = playerName;
      this.teamId = teamId;
    }

    private PlayerMatchStatistics freeze() {
      return new PlayerMatchStatistics(
          playerId, playerName, teamId, damageDealt, eliminations, downs);
    }
  }
}
