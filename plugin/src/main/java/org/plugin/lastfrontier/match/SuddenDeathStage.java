package org.plugin.lastfrontier.match;

/** One maximum-health damage step measured from the start of sudden death. */
public record SuddenDeathStage(int elapsedSeconds, double damagePercent) {

  public SuddenDeathStage {
    if (elapsedSeconds < 0) {
      throw new IllegalArgumentException("sudden-death elapsed seconds must not be negative");
    }
    if (!Double.isFinite(damagePercent) || damagePercent <= 0.0 || damagePercent > 100.0) {
      throw new IllegalArgumentException("sudden-death damage percent must be within (0, 100]");
    }
  }
}
