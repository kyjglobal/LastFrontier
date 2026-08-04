package org.plugin.lastfrontier.participant;

import java.util.Objects;
import java.util.UUID;

/** Mutable connection and team metadata for one game participant. */
public final class Participant {

  private final UUID uniqueId;
  private String playerName;
  private ParticipantState state;
  private Integer teamId;
  private boolean connected;

  public Participant(
      UUID uniqueId,
      String playerName,
      ParticipantState state,
      Integer teamId,
      boolean connected) {
    this.uniqueId = Objects.requireNonNull(uniqueId, "uniqueId");
    this.playerName = Objects.requireNonNull(playerName, "playerName");
    this.state = Objects.requireNonNull(state, "state");
    this.teamId = teamId;
    this.connected = connected;
  }

  public UUID getUniqueId() {
    return uniqueId;
  }

  public String getPlayerName() {
    return playerName;
  }

  public void setPlayerName(String playerName) {
    this.playerName = Objects.requireNonNull(playerName, "playerName");
  }

  public ParticipantState getState() {
    return state;
  }

  public void setState(ParticipantState state) {
    this.state = Objects.requireNonNull(state, "state");
  }

  public Integer getTeamId() {
    return teamId;
  }

  public void setTeamId(Integer teamId) {
    this.teamId = teamId;
  }

  public boolean isConnected() {
    return connected;
  }

  public void setConnected(boolean connected) {
    this.connected = connected;
  }
}
