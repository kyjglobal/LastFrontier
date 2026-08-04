package org.plugin.lastfrontier.border;

/** Pure phase-plus-distance damage calculation expressed as maximum-health percentages. */
public final class BorderDamageModel {

  public double damagePercent(
      double phaseDamagePercent,
      double distanceDamagePercentPerQuarter,
      double currentBorderSize,
      double outsideDistance) {
    requirePercent(phaseDamagePercent, "phaseDamagePercent");
    requirePercent(distanceDamagePercentPerQuarter, "distanceDamagePercentPerQuarter");
    if (!Double.isFinite(currentBorderSize) || currentBorderSize <= 0.0) {
      throw new IllegalArgumentException("currentBorderSize must be finite and positive");
    }
    if (!Double.isFinite(outsideDistance) || outsideDistance < 0.0) {
      throw new IllegalArgumentException("outsideDistance must be finite and non-negative");
    }
    if (outsideDistance == 0.0) {
      return 0.0;
    }
    double quarterSize = currentBorderSize / 4.0;
    long distanceSteps = (long) Math.floor(outsideDistance / quarterSize);
    return phaseDamagePercent + distanceSteps * distanceDamagePercentPerQuarter;
  }

  public double damageAmount(
      double maximumHealth,
      double intervalTicks,
      double phaseDamagePercent,
      double distanceDamagePercentPerQuarter,
      double currentBorderSize,
      double outsideDistance) {
    if (!Double.isFinite(maximumHealth) || maximumHealth <= 0.0) {
      throw new IllegalArgumentException("maximumHealth must be finite and positive");
    }
    if (!Double.isFinite(intervalTicks) || intervalTicks <= 0.0) {
      throw new IllegalArgumentException("intervalTicks must be finite and positive");
    }
    double percent =
        damagePercent(
            phaseDamagePercent,
            distanceDamagePercentPerQuarter,
            currentBorderSize,
            outsideDistance);
    return maximumHealth * (percent / 100.0) * (intervalTicks / 20.0);
  }

  private void requirePercent(double value, String name) {
    if (!Double.isFinite(value) || value < 0.0 || value > 100.0) {
      throw new IllegalArgumentException(name + " must be between 0 and 100");
    }
  }
}
