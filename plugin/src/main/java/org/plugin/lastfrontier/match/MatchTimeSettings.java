package org.plugin.lastfrontier.match;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import org.bukkit.configuration.ConfigurationSection;

/** Match hard-limit and escalating sudden-death settings. */
public record MatchTimeSettings(
    int maximumDurationSeconds,
    boolean suddenDeathEnabled,
    int suddenDeathStartSeconds,
    int damageIntervalTicks,
    List<SuddenDeathStage> stages) {

  public MatchTimeSettings {
    if (maximumDurationSeconds < 60 || maximumDurationSeconds > 86_400) {
      throw new IllegalArgumentException("game.maximum-duration-seconds must be within 60-86400");
    }
    if (suddenDeathStartSeconds < 0 || suddenDeathStartSeconds >= maximumDurationSeconds) {
      throw new IllegalArgumentException(
          "game.sudden-death.start-at-seconds must be before the maximum duration");
    }
    if (damageIntervalTicks < 1 || damageIntervalTicks > 200) {
      throw new IllegalArgumentException(
          "game.sudden-death.damage-interval-ticks must be within 1-200");
    }
    stages = List.copyOf(stages);
    if (suddenDeathEnabled && (stages.isEmpty() || stages.get(0).elapsedSeconds() != 0)) {
      throw new IllegalArgumentException("enabled sudden death requires a stage beginning at 0 seconds");
    }
    int previous = -1;
    for (SuddenDeathStage stage : stages) {
      if (stage.elapsedSeconds() <= previous) {
        throw new IllegalArgumentException("sudden-death stages must be strictly ordered");
      }
      previous = stage.elapsedSeconds();
    }
  }

  public static MatchTimeSettings from(ConfigurationSection configuration) {
    ConfigurationSection sudden = configuration.getConfigurationSection("game.sudden-death");
    if (sudden == null) {
      throw new IllegalArgumentException("missing game.sudden-death configuration section");
    }
    List<SuddenDeathStage> stages = new ArrayList<>();
    for (Map<?, ?> raw : sudden.getMapList("stages")) {
      stages.add(
          new SuddenDeathStage(
              integer(raw, "elapsed-seconds"), number(raw, "damage-percent")));
    }
    stages.sort(Comparator.comparingInt(SuddenDeathStage::elapsedSeconds));
    return new MatchTimeSettings(
        configuration.getInt("game.maximum-duration-seconds"),
        sudden.getBoolean("enabled"),
        sudden.getInt("start-at-seconds"),
        sudden.getInt("damage-interval-ticks"),
        stages);
  }

  private static int integer(Map<?, ?> values, String key) {
    Object value = values.get(key);
    if (!(value instanceof Number number)
        || !Double.isFinite(number.doubleValue())
        || number.doubleValue() != Math.rint(number.doubleValue())) {
      throw new IllegalArgumentException("game.sudden-death.stages." + key + " must be an integer");
    }
    return number.intValue();
  }

  private static double number(Map<?, ?> values, String key) {
    Object value = values.get(key);
    if (!(value instanceof Number number) || !Double.isFinite(number.doubleValue())) {
      throw new IllegalArgumentException("game.sudden-death.stages." + key + " must be a number");
    }
    return number.doubleValue();
  }
}
