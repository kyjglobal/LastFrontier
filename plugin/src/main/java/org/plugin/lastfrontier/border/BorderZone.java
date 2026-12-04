package org.plugin.lastfrontier.border;

/** Immutable square border area used by read-only consumers such as the game UI. */
public record BorderZone(BorderPoint center, double size) {

  public BorderZone {
    if (center == null) {
      throw new IllegalArgumentException("center must not be null");
    }
    if (!Double.isFinite(size) || size <= 0.0) {
      throw new IllegalArgumentException("size must be a finite positive number");
    }
  }

  public boolean contains(double x, double z) {
    if (!Double.isFinite(x) || !Double.isFinite(z)) {
      return false;
    }
    double halfSize = size / 2.0;
    return Math.abs(x - center.x()) <= halfSize && Math.abs(z - center.z()) <= halfSize;
  }

  /** Returns the shortest axis distance outside this square, or zero inside it. */
  public double outsideDistance(double x, double z) {
    if (!Double.isFinite(x) || !Double.isFinite(z)) {
      throw new IllegalArgumentException("coordinates must be finite");
    }
    double halfSize = size / 2.0;
    double outsideX = Math.max(0.0, Math.abs(x - center.x()) - halfSize);
    double outsideZ = Math.max(0.0, Math.abs(z - center.z()) - halfSize);
    return Math.max(outsideX, outsideZ);
  }
}
