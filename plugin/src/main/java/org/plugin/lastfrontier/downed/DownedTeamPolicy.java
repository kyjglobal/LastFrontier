package org.plugin.lastfrontier.downed;

import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.plugin.lastfrontier.participant.Participant;
import org.plugin.lastfrontier.participant.ParticipantState;

/** Pure team rules used to decide whether a lethal hit may enter the downed state. */
public final class DownedTeamPolicy {

  private DownedTeamPolicy() {}

  public static boolean hasOtherStandingTeammate(
      Collection<Participant> participants, Participant target) {
    Objects.requireNonNull(participants, "participants");
    Objects.requireNonNull(target, "target");
    return participants.stream()
        .anyMatch(
            participant ->
                participant.getTeamId() != null
                    && participant.getTeamId().equals(target.getTeamId())
                    && !participant.getUniqueId().equals(target.getUniqueId())
                    && participant.getState() == ParticipantState.ALIVE);
  }

  public static List<UUID> activeTeamMembers(
      Collection<Participant> participants, int teamId) {
    Objects.requireNonNull(participants, "participants");
    return participants.stream()
        .filter(
            participant ->
                participant.getTeamId() != null
                    && participant.getTeamId() == teamId
                    && (participant.getState() == ParticipantState.ALIVE
                        || participant.getState() == ParticipantState.DOWNED))
        .map(Participant::getUniqueId)
        .toList();
  }
}
