package org.plugin.lastfrontier.resource;

import java.util.List;
import java.util.Locale;
import org.bukkit.Sound;
import org.bukkit.configuration.file.YamlConfiguration;

/** Validated visual and audio settings for a landed supply smoke signal. */
public record SupplySignalSettings(
    boolean enabled,
    int intervalTicks,
    int denseSeconds,
    int durationSeconds,
    double renderDistance,
    double windStrength,
    float dustSize,
    int smokeIntervalTicks,
    int smokeParticles,
    boolean stopWhenEmpty,
    int burstParticles,
    double burstRadius,
    Sound spawnSound,
    float soundVolume,
    float soundPitch,
    List<SupplySignalLayer> layers) {

  private static final String ROOT = "signal.";

  public static final SupplySignalSettings DEFAULTS =
      new SupplySignalSettings(
          true,
          5,
          30,
          180,
          192.0,
          2.0,
          3.0F,
          20,
          1,
          true,
          60,
          2.5,
          Sound.ENTITY_FIREWORK_ROCKET_LARGE_BLAST,
          0.8F,
          0.8F,
          List.of(
              new SupplySignalLayer(0.0, 6.0, 0.6, 14, 7, 190, 15, 15),
              new SupplySignalLayer(6.0, 16.0, 1.5, 18, 9, 230, 35, 25),
              new SupplySignalLayer(16.0, 28.0, 3.0, 22, 11, 130, 0, 0)));

  public SupplySignalSettings {
    if (intervalTicks < 1 || intervalTicks > 200) {
      throw new IllegalArgumentException("supply signal interval-ticks must be between 1 and 200");
    }
    if (denseSeconds < 0 || denseSeconds > 3_600) {
      throw new IllegalArgumentException("supply signal dense-seconds must be between 0 and 3600");
    }
    if (durationSeconds < 1 || durationSeconds > 3_600 || denseSeconds > durationSeconds) {
      throw new IllegalArgumentException(
          "supply signal duration-seconds must be between 1 and 3600 and not shorter than dense-seconds");
    }
    validateFiniteRange(renderDistance, 16.0, 512.0, "render-distance");
    validateFiniteRange(windStrength, 0.0, 16.0, "wind-strength");
    validateFiniteRange(dustSize, 0.1, 4.0, "dust-size");
    if (smokeIntervalTicks < 1 || smokeIntervalTicks > 200) {
      throw new IllegalArgumentException(
          "supply signal smoke-interval-ticks must be between 1 and 200");
    }
    if (smokeParticles < 0 || smokeParticles > 20) {
      throw new IllegalArgumentException("supply signal smoke-particles must be between 0 and 20");
    }
    if (burstParticles < 0 || burstParticles > 500) {
      throw new IllegalArgumentException("supply signal burst-particles must be between 0 and 500");
    }
    validateFiniteRange(burstRadius, 0.0, 16.0, "burst-radius");
    if (spawnSound == null) {
      throw new IllegalArgumentException("supply signal spawn-sound must not be null");
    }
    validateFiniteRange(soundVolume, 0.0, 10.0, "sound-volume");
    validateFiniteRange(soundPitch, 0.0, 2.0, "sound-pitch");
    layers = List.copyOf(layers);
    if (layers.isEmpty()) {
      throw new IllegalArgumentException("supply signal must contain at least one layer");
    }
    double previousMaximum = -1.0;
    for (SupplySignalLayer layer : layers) {
      if (layer.minimumHeight() < previousMaximum) {
        throw new IllegalArgumentException("supply signal layers must be ordered and non-overlapping");
      }
      previousMaximum = layer.maximumHeight();
    }
  }

  static SupplySignalSettings from(YamlConfiguration configuration) {
    if (!configuration.isConfigurationSection("signal")) {
      return DEFAULTS;
    }
    SupplySignalSettings defaults = DEFAULTS;
    List<SupplySignalLayer> configuredLayers =
        configuration.isSet(ROOT + "layers")
            ? readLayers(configuration)
            : defaults.layers();
    return new SupplySignalSettings(
        optionalBoolean(configuration, ROOT + "enabled", defaults.enabled()),
        optionalInteger(configuration, ROOT + "interval-ticks", defaults.intervalTicks()),
        optionalInteger(configuration, ROOT + "dense-seconds", defaults.denseSeconds()),
        optionalInteger(configuration, ROOT + "duration-seconds", defaults.durationSeconds()),
        optionalNumber(configuration, ROOT + "render-distance", defaults.renderDistance()),
        optionalNumber(configuration, ROOT + "wind-strength", defaults.windStrength()),
        (float) optionalNumber(configuration, ROOT + "dust-size", defaults.dustSize()),
        optionalInteger(
            configuration, ROOT + "smoke-interval-ticks", defaults.smokeIntervalTicks()),
        optionalInteger(configuration, ROOT + "smoke-particles", defaults.smokeParticles()),
        optionalBoolean(
            configuration, ROOT + "stop-when-empty", defaults.stopWhenEmpty()),
        optionalInteger(configuration, ROOT + "burst-particles", defaults.burstParticles()),
        optionalNumber(configuration, ROOT + "burst-radius", defaults.burstRadius()),
        optionalSound(configuration, ROOT + "spawn-sound", defaults.spawnSound()),
        (float) optionalNumber(configuration, ROOT + "sound-volume", defaults.soundVolume()),
        (float) optionalNumber(configuration, ROOT + "sound-pitch", defaults.soundPitch()),
        configuredLayers);
  }

  public boolean isDense(long elapsedTicks) {
    return elapsedTicks < denseSeconds * 20L;
  }

  public boolean isExpired(long elapsedTicks) {
    return elapsedTicks >= durationSeconds * 20L;
  }

  public int particlesFor(SupplySignalLayer layer, long elapsedTicks) {
    return isDense(elapsedTicks) ? layer.denseParticles() : layer.sparseParticles();
  }

  public double maximumHeight() {
    return layers.get(layers.size() - 1).maximumHeight();
  }

  private static List<SupplySignalLayer> readLayers(YamlConfiguration configuration) {
    if (!configuration.isList(ROOT + "layers")) {
      throw new IllegalArgumentException("configuration value 'signal.layers' must be a list");
    }
    return configuration.getMapList(ROOT + "layers").stream()
        .map(SupplySignalLayer::from)
        .toList();
  }

  private static boolean optionalBoolean(
      YamlConfiguration configuration, String path, boolean fallback) {
    Object value = configuration.get(path);
    if (value == null) {
      return fallback;
    }
    if (!(value instanceof Boolean result)) {
      throw new IllegalArgumentException("configuration value '" + path + "' must be a boolean");
    }
    return result;
  }

  private static int optionalInteger(
      YamlConfiguration configuration, String path, int fallback) {
    double value = optionalNumber(configuration, path, fallback);
    if (value != Math.rint(value)
        || value < Integer.MIN_VALUE
        || value > Integer.MAX_VALUE) {
      throw new IllegalArgumentException("configuration value '" + path + "' must be an integer");
    }
    return (int) value;
  }

  private static double optionalNumber(
      YamlConfiguration configuration, String path, double fallback) {
    Object value = configuration.get(path);
    if (value == null) {
      return fallback;
    }
    if (!(value instanceof Number number) || !Double.isFinite(number.doubleValue())) {
      throw new IllegalArgumentException("configuration value '" + path + "' must be a number");
    }
    return number.doubleValue();
  }

  private static Sound optionalSound(
      YamlConfiguration configuration, String path, Sound fallback) {
    Object value = configuration.get(path);
    if (value == null) {
      return fallback;
    }
    if (!(value instanceof String name)) {
      throw new IllegalArgumentException("configuration value '" + path + "' must be a sound name");
    }
    try {
      return Sound.valueOf(name.toUpperCase(Locale.ROOT));
    } catch (IllegalArgumentException exception) {
      throw new IllegalArgumentException("unknown sound in configuration: " + name, exception);
    }
  }

  private static void validateFiniteRange(
      double value, double minimum, double maximum, String name) {
    if (!Double.isFinite(value) || value < minimum || value > maximum) {
      throw new IllegalArgumentException(
          "supply signal " + name + " must be between " + minimum + " and " + maximum);
    }
  }
}
