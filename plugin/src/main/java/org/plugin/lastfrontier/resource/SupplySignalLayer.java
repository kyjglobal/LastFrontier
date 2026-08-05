package org.plugin.lastfrontier.resource;

import java.util.Map;
import org.bukkit.Color;
import org.bukkit.Particle;

/** One configurable height band in the supply smoke plume. */
public record SupplySignalLayer(
    double minimumHeight,
    double maximumHeight,
    double radius,
    int denseParticles,
    int sparseParticles,
    int red,
    int green,
    int blue) {

  public SupplySignalLayer {
    validateFiniteRange(minimumHeight, 0.0, 128.0, "minimum-height");
    validateFiniteRange(maximumHeight, 0.1, 128.0, "maximum-height");
    if (maximumHeight <= minimumHeight) {
      throw new IllegalArgumentException(
          "supply signal layer maximum-height must be greater than minimum-height");
    }
    validateFiniteRange(radius, 0.0, 16.0, "radius");
    validateParticleCount(denseParticles, "dense-particles");
    validateParticleCount(sparseParticles, "sparse-particles");
    validateColor(red, "red");
    validateColor(green, "green");
    validateColor(blue, "blue");
  }

  static SupplySignalLayer from(Map<?, ?> values) {
    return new SupplySignalLayer(
        number(values, "minimum-height"),
        number(values, "maximum-height"),
        number(values, "radius"),
        integer(values, "dense-particles"),
        integer(values, "sparse-particles"),
        integer(values, "red"),
        integer(values, "green"),
        integer(values, "blue"));
  }

  public double centerHeight() {
    return (minimumHeight + maximumHeight) / 2.0;
  }

  public double verticalSpread() {
    return (maximumHeight - minimumHeight) / 6.0;
  }

  public Particle.DustOptions dust(float size) {
    return new Particle.DustOptions(Color.fromRGB(red, green, blue), size);
  }

  private static double number(Map<?, ?> values, String key) {
    Object value = values.get(key);
    if (!(value instanceof Number number) || !Double.isFinite(number.doubleValue())) {
      throw new IllegalArgumentException("supply signal layer '" + key + "' must be a number");
    }
    return number.doubleValue();
  }

  private static int integer(Map<?, ?> values, String key) {
    double value = number(values, key);
    if (value != Math.rint(value)
        || value < Integer.MIN_VALUE
        || value > Integer.MAX_VALUE) {
      throw new IllegalArgumentException("supply signal layer '" + key + "' must be an integer");
    }
    return (int) value;
  }

  private static void validateFiniteRange(
      double value, double minimum, double maximum, String name) {
    if (!Double.isFinite(value) || value < minimum || value > maximum) {
      throw new IllegalArgumentException(
          "supply signal layer " + name + " must be between " + minimum + " and " + maximum);
    }
  }

  private static void validateParticleCount(int value, String name) {
    if (value < 0 || value > 100) {
      throw new IllegalArgumentException(
          "supply signal layer " + name + " must be between 0 and 100");
    }
  }

  private static void validateColor(int value, String name) {
    if (value < 0 || value > 255) {
      throw new IllegalArgumentException(
          "supply signal layer " + name + " must be between 0 and 255");
    }
  }
}
