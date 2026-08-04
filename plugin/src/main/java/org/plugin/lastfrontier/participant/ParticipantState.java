package org.plugin.lastfrontier.participant;

/** Runtime state of a player who belongs to the current game. */
public enum ParticipantState {
  ALIVE,
  DOWNED,
  ELIMINATED,
  SPECTATING
}
