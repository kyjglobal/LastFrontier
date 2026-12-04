package org.plugin.lastfrontier.lobby;

/** Determines whether players choose teams or the server balances everyone at match start. */
public enum TeamAssignmentMode {
  DIRECT,
  RANDOM;

  public String displayName() {
    return this == DIRECT ? "직접 선택" : "전체 랜덤";
  }
}
