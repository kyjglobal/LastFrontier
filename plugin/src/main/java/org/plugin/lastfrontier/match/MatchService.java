package org.plugin.lastfrontier.match;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import org.plugin.lastfrontier.participant.Participant;
import org.plugin.lastfrontier.participant.ParticipantRegistry;
import org.plugin.lastfrontier.participant.ParticipantState;

/** Pure participant-state and team-survival rules for one match. */
public final class MatchService {

  private final ParticipantRegistry participants;
  private MatchOutcome outcome = MatchOutcome.inProgress(Map.of());

  public MatchService(ParticipantRegistry participants) {
    this.participants = Objects.requireNonNull(participants, "participants");
  }

  public void start() {
    outcome = MatchOutcome.inProgress(aliveByTeam());
  }

  public void reset() {
    outcome = MatchOutcome.inProgress(Map.of());
  }

  public EliminationResult eliminate(UUID uniqueId) {
    EliminationBatchResult batch = eliminateAll(List.of(uniqueId));
    return new EliminationResult(batch.changed(), batch.outcome());
  }

  public EliminationBatchResult eliminateAll(Collection<UUID> uniqueIds) {
    Objects.requireNonNull(uniqueIds, "uniqueIds");
    if (outcome.isTerminal()) {
      return new EliminationBatchResult(List.of(), outcome);
    }

    List<UUID> changed = new ArrayList<>();
    for (UUID uniqueId : uniqueIds) {
      Objects.requireNonNull(uniqueId, "uniqueIds element");
      Participant participant = participants.find(uniqueId).orElse(null);
      if (participant == null
          || !isAlive(participant.getState())
          || participant.getTeamId() == null) {
        continue;
      }
      participant.setState(ParticipantState.ELIMINATED);
      changed.add(uniqueId);
    }
    if (changed.isEmpty()) {
      return new EliminationBatchResult(List.of(), outcome);
    }
    Map<Integer, Integer> aliveByTeam = aliveByTeam();
    outcome = switch (aliveByTeam.size()) {
      case 0 -> MatchOutcome.draw(aliveByTeam);
      case 1 -> MatchOutcome.victory(aliveByTeam.keySet().iterator().next(), aliveByTeam);
      default -> MatchOutcome.inProgress(aliveByTeam);
    };
    return new EliminationBatchResult(changed, outcome);
  }

  public boolean canEliminate(UUID uniqueId) {
    if (outcome.isTerminal()) {
      return false;
    }
    return participants
        .find(uniqueId)
        .filter(participant -> participant.getTeamId() != null)
        .map(participant -> isAlive(participant.getState()))
        .orElse(false);
  }

  public MatchOutcome getOutcome() {
    return outcome;
  }

  public boolean forceOutcome(MatchOutcome forcedOutcome) {
    Objects.requireNonNull(forcedOutcome, "forcedOutcome");
    if (outcome.isTerminal() || !forcedOutcome.isTerminal()) {
      return false;
    }
    outcome = forcedOutcome;
    return true;
  }

  private Map<Integer, Integer> aliveByTeam() {
    Map<Integer, Integer> counts = new LinkedHashMap<>();
    for (Participant participant : participants.all()) {
      if (participant.getTeamId() != null && isAlive(participant.getState())) {
        counts.merge(participant.getTeamId(), 1, Integer::sum);
      }
    }
    return counts;
  }

  private boolean isAlive(ParticipantState state) {
    return state == ParticipantState.ALIVE || state == ParticipantState.DOWNED;
  }
}
