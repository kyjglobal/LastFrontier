package org.plugin.lastfrontier.border;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.StringReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

class BorderSettingsTest {

  @Test
  void bundledConfigurationUsesTheSeventeenMinuteSevenStagePlan() {
    BorderSettings settings =
        BorderSettings.from(
            YamlConfiguration.loadConfiguration(
                new InputStreamReader(
                    getClass().getClassLoader().getResourceAsStream("border.yml"),
                    StandardCharsets.UTF_8)));

    assertEquals(List.of(2500.0, 1800.0, 1200.0, 750.0, 350.0, 100.0, 10.0),
        settings.stages().stream().map(BorderStage::size).toList());
    assertEquals(List.of(240, 150, 100, 70, 40, 20, 0),
        settings.stages().stream().map(BorderStage::waitSeconds).toList());
    assertEquals(List.of(90, 75, 70, 60, 45, 40, 0),
        settings.stages().stream().map(BorderStage::shrinkSeconds).toList());
    assertEquals(List.of(1.25, 1.875, 2.5, 3.75, 5.0, 7.5, 12.5),
        settings.stages().stream().map(BorderStage::outsideDamagePercent).toList());
    assertEquals(20, settings.damageIntervalTicks());
    assertEquals(0.0625, settings.distanceDamagePercentPerQuarter());
    assertEquals(true, settings.particleWall().enabled());
    assertEquals(5, settings.particleWall().intervalTicks());
    assertEquals(64.0, settings.particleWall().renderDistance());
    assertEquals(24.0, settings.particleWall().wallHeight());
    assertEquals(8, settings.particleWall().accentParticlesPerSegment());
    assertEquals(1.2F, settings.particleWall().accentParticleSize());
  }

  @Test
  void yamlLoadsAllDocumentedValues() {
    YamlConfiguration yaml =
        YamlConfiguration.loadConfiguration(
            new StringReader(
                """
                initial-center:
                  min-x: -1000
                  max-x: 1000
                  min-z: -500
                  max-z: 500
                warning-distance: 7
                warning-time-seconds: 20
                damage-interval-ticks: 10
                distance-damage-percent-per-quarter: 0.5
                stages:
                  - size: 2500
                    wait-seconds: 500
                    shrink-seconds: 143
                    outside-damage-percent: 1.5
                  - size: 10
                    wait-seconds: 0
                    shrink-seconds: 0
                    outside-damage-percent: 20
                """));

    BorderSettings settings = BorderSettings.from(yaml);

    assertEquals(-1000, settings.minCenterX());
    assertEquals(1000, settings.maxCenterX());
    assertEquals(7, settings.warningDistance());
    assertEquals(20, settings.warningTimeSeconds());
    assertEquals(10, settings.damageIntervalTicks());
    assertEquals(0.5, settings.distanceDamagePercentPerQuarter());
    assertEquals(BorderParticleSettings.DEFAULTS, settings.particleWall());
    assertEquals(
        List.of(new BorderStage(2500, 500, 143, 1.5), new BorderStage(10, 0, 0, 20)),
        settings.stages());
  }

  @Test
  void invalidCenterAndDamageValuesAreRejected() {
    List<BorderStage> stages = List.of(new BorderStage(100, 0, 0, 1));
    assertThrows(
        IllegalArgumentException.class,
        () -> new BorderSettings(1, -1, 0, 0, 5, 15, 20, 0.25, stages));
    assertThrows(
        IllegalArgumentException.class,
        () -> new BorderSettings(0, 0, 0, 0, -1, 15, 20, 0.25, stages));
    assertThrows(
        IllegalArgumentException.class,
        () -> new BorderSettings(0, 0, 0, 0, 5, 15, 0, 0.25, stages));
  }

  @Test
  void invalidParticleWallValuesAreRejected() {
    YamlConfiguration yaml =
        YamlConfiguration.loadConfiguration(
            new StringReader(
                """
                initial-center: {min-x: 0, max-x: 0, min-z: 0, max-z: 0}
                warning-distance: 5
                warning-time-seconds: 15
                damage-interval-ticks: 20
                distance-damage-percent-per-quarter: 0.25
                particle-wall:
                  interval-ticks: 0
                stages:
                  - size: 100
                    wait-seconds: 0
                    shrink-seconds: 0
                    outside-damage-percent: 1
                """));

    assertThrows(IllegalArgumentException.class, () -> BorderSettings.from(yaml));
  }

  @Test
  void increasingDuplicateAndNonPositiveSizesAreRejected() {
    assertThrows(
        IllegalArgumentException.class,
        () -> settings(List.of(new BorderStage(100, 0, 0, 1), new BorderStage(100, 0, 0, 1))));
    assertThrows(
        IllegalArgumentException.class,
        () -> settings(List.of(new BorderStage(100, 0, 0, 1), new BorderStage(200, 0, 0, 1))));
    assertThrows(IllegalArgumentException.class, () -> new BorderStage(0, 0, 0, 1));
  }

  @Test
  void negativeOrFractionalTimesAreRejected() {
    assertThrows(IllegalArgumentException.class, () -> new BorderStage(100, -1, 0, 1));
    YamlConfiguration yaml =
        YamlConfiguration.loadConfiguration(
            new StringReader(
                """
                initial-center: {min-x: 0, max-x: 0, min-z: 0, max-z: 0}
                warning-distance: 5
                warning-time-seconds: 15
                damage-interval-ticks: 20
                distance-damage-percent-per-quarter: 0.25
                stages:
                  - size: 100
                    wait-seconds: -0.5
                    shrink-seconds: 0
                    outside-damage-percent: 1
                """));
    assertThrows(IllegalArgumentException.class, () -> BorderSettings.from(yaml));
  }

  @Test
  void emptyStagesAndWorldLimitOverflowAreRejected() {
    assertThrows(IllegalArgumentException.class, () -> settings(List.of()));
    assertThrows(
        IllegalArgumentException.class,
        () ->
            new BorderSettings(
                29_999_900,
                29_999_900,
                0,
                0,
                5,
                15,
                20,
                0.25,
                List.of(new BorderStage(1000, 0, 0, 1))));
  }

  private BorderSettings settings(List<BorderStage> stages) {
    return new BorderSettings(0, 0, 0, 0, 5, 15, 20, 0.25, stages);
  }
}
