package org.plugin.lastfrontier.match;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

class MatchTimeSettingsTest {

  @Test
  void loadsBundledTwentyMinutePlan() {
    YamlConfiguration configuration =
        YamlConfiguration.loadConfiguration(new File("src/main/resources/config.yml"));

    MatchTimeSettings settings = MatchTimeSettings.from(configuration);

    assertEquals(1200, settings.maximumDurationSeconds());
    assertEquals(1080, settings.suddenDeathStartSeconds());
    assertTrue(settings.suddenDeathEnabled());
    assertEquals(4, settings.stages().size());
    assertEquals(20.0, settings.stages().get(3).damagePercent());
  }
}
