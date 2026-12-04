package org.plugin.lastfrontier.border;

/** Immutable horizontal center of a world border stage. */
public record BorderPoint(double x, double z) {

  public BorderPoint {
    if (!Double.isFinite(x) || !Double.isFinite(z)) {
      throw new IllegalArgumentException("border center coordinates must be finite");
    }
  }

  public BorderPoint interpolate(BorderPoint target, double progress) {
    double boundedProgress = Math.max(0.0, Math.min(1.0, progress));
    return new BorderPoint(
        x + (target.x - x) * boundedProgress,
        z + (target.z - z) * boundedProgress);
  }
}
