package org.plugin.lastfrontier.match;

/** UI projection of the match clock. */
public record MatchTimeUiState(boolean suddenDeath, int remainingSeconds, double damagePercent) {

  public static MatchTimeUiState inactive() {
    return new MatchTimeUiState(false, 0, 0.0);
  }
}
