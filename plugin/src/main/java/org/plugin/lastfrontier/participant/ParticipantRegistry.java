package org.plugin.lastfrontier.participant;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

/** Owns participants independently of Bukkit connection objects. */
public final class ParticipantRegistry {

  private final Map<UUID, Participant> participants = new LinkedHashMap<>();

  public Participant registerInitial(UUID uniqueId, String playerName, int teamId) {
    Participant participant =
        new Participant(uniqueId, playerName, ParticipantState.ALIVE, teamId, true);
    participants.put(uniqueId, participant);
    return participant;
  }

  public Participant registerSpectator(UUID uniqueId, String playerName) {
    Participant participant =
        new Participant(uniqueId, playerName, ParticipantState.SPECTATING, null, true);
    participants.put(uniqueId, participant);
    return participant;
  }

  public Optional<Participant> find(UUID uniqueId) {
    return Optional.ofNullable(participants.get(uniqueId));
  }

  public boolean markDisconnected(UUID uniqueId) {
    Participant participant = participants.get(uniqueId);
    if (participant == null) {
      return false;
    }
    participant.setConnected(false);
    return true;
  }

  public Optional<Participant> reconnect(UUID uniqueId, String playerName) {
    Participant participant = participants.get(uniqueId);
    if (participant == null) {
      return Optional.empty();
    }
    participant.setPlayerName(playerName);
    participant.setConnected(true);
    return Optional.of(participant);
  }

  public Collection<Participant> all() {
    return Collections.unmodifiableCollection(participants.values());
  }

  public int size() {
    return participants.size();
  }

  public String statusSummary() {
    long connected = participants.values().stream().filter(Participant::isConnected).count();
    String states =
        participants.values().stream()
            .collect(
                Collectors.groupingBy(
                    participant -> participant.getState().name(),
                    LinkedHashMap::new,
                    Collectors.counting()))
            .entrySet()
            .stream()
            .map(entry -> entry.getKey() + "=" + entry.getValue())
            .collect(Collectors.joining(",", "{", "}"));
    return "participants="
        + participants.size()
        + ", connected="
        + connected
        + ", states="
        + states;
  }

  public void clear() {
    participants.clear();
  }
}
