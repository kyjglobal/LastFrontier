package org.plugin.lastfrontier.lobby;

/** User-facing validation result for a lobby start or countdown. */
public record LobbyStartCheck(boolean allowed, String reason) {

  public static LobbyStartCheck allow() {
    return new LobbyStartCheck(true, "");
  }

  public static LobbyStartCheck deny(String reason) {
    return new LobbyStartCheck(false, reason);
  }
}
