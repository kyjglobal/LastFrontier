package org.plugin.lastfrontier.border;

/** Complete client-side world-border state required by the initialize-border packet. */
public record BorderClientState(
    double centerX,
    double centerZ,
    double currentSize,
    double targetSize,
    long transitionMillis,
    int absoluteMaximumSize,
    int warningDistance,
    int warningTimeSeconds) {

  public BorderClientState {
    if (!Double.isFinite(centerX) || !Double.isFinite(centerZ)) {
      throw new IllegalArgumentException("border center must be finite");
    }
    if (!Double.isFinite(currentSize) || currentSize <= 0.0) {
      throw new IllegalArgumentException("current border size must be finite and positive");
    }
    if (!Double.isFinite(targetSize) || targetSize <= 0.0) {
      throw new IllegalArgumentException("target border size must be finite and positive");
    }
    if (transitionMillis < 0L) {
      throw new IllegalArgumentException("border transition time must not be negative");
    }
    if (absoluteMaximumSize < 1 || warningDistance < 0 || warningTimeSeconds < 0) {
      throw new IllegalArgumentException("border packet integer values must not be negative");
    }
  }
}
