package org.plugin.lastfrontier.border;

/** One border size, timing, and fixed outside-damage rate. */
public record BorderStage(
    double size, int waitSeconds, int shrinkSeconds, double outsideDamagePercent) {

  public BorderStage {
    if (!Double.isFinite(size) || size <= 0.0 || size > 59_999_968.0) {
      throw new IllegalArgumentException(
          "border stage size must be greater than 0 and at most 59999968");
    }
    if (waitSeconds < 0 || waitSeconds > 86_400) {
      throw new IllegalArgumentException("border stage wait-seconds must be between 0 and 86400");
    }
    if (shrinkSeconds < 0 || shrinkSeconds > 86_400) {
      throw new IllegalArgumentException("border stage shrink-seconds must be between 0 and 86400");
    }
    if (!Double.isFinite(outsideDamagePercent)
        || outsideDamagePercent < 0.0
        || outsideDamagePercent > 100.0) {
      throw new IllegalArgumentException(
          "border stage outside-damage-percent must be between 0 and 100");
    }
  }
}
