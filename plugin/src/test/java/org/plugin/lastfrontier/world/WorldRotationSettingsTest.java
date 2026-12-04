package org.plugin.lastfrontier.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.nio.file.Path;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

class WorldRotationSettingsTest {

  @Test
  void readsValidSettings() {
    YamlConfiguration configuration = new YamlConfiguration();
    configuration.set("worlds.lobby.name", "LastFrontier_lobby");
    configuration.set("game.world", "LastFrontier_match");
    configuration.set("worlds.match.region-size", 2500);
    configuration.set("worlds.match.region-spacing", 4000);
    configuration.set("worlds.match.matches-before-reset", 9);

    WorldRotationSettings settings = WorldRotationSettings.from(configuration);

    assertEquals("LastFrontier_lobby", settings.lobbyWorldName());
    assertEquals("LastFrontier_match", settings.matchWorldName());
    assertEquals(2500.0, settings.regionSize());
    assertEquals(4000, settings.regionSpacing());
    assertEquals(9, settings.matchesBeforeReset());
  }

  @Test
  void rejectsIdenticalWorldsAndOverlappingRegions() {
    assertThrows(
        IllegalArgumentException.class,
        () -> new WorldRotationSettings("same", "same", 2500, 4000, 9));
    assertThrows(
        IllegalArgumentException.class,
        () -> new WorldRotationSettings("lobby", "match", 2500, 2499, 9));
  }

  @Test
  void onlyResolvesDirectChildrenOfTheServerFolder() {
    Path container = Path.of("server").toAbsolutePath().normalize();

    assertEquals(
        container.resolve("LastFrontier_match"),
        WorldRotationSettings.resolveDirectWorldFolder(container, "LastFrontier_match"));
    assertThrows(
        IllegalArgumentException.class,
        () -> WorldRotationSettings.resolveDirectWorldFolder(container, "../world"));
    assertThrows(
        IllegalArgumentException.class,
        () -> WorldRotationSettings.resolveDirectWorldFolder(container, "nested/world"));
  }
}
