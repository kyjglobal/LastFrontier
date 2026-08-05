package org.plugin.lastfrontier.management;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.File;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

class ConfigurationValidatorTest {

  @Test
  void acceptsTheBundledMainConfiguration() {
    YamlConfiguration configuration =
        YamlConfiguration.loadConfiguration(new File("src/main/resources/config.yml"));

    assertDoesNotThrow(() -> ConfigurationValidator.validateMain(configuration));
    assertEquals(5, configuration.getInt("lobby.countdown-seconds"));
  }

  @Test
  void rejectsWrongTypesInsteadOfSilentlyCoercingThem() {
    YamlConfiguration configuration =
        YamlConfiguration.loadConfiguration(new File("src/main/resources/config.yml"));
    configuration.set("game.min-players", "two");

    assertThrows(
        IllegalArgumentException.class, () -> ConfigurationValidator.validateMain(configuration));
  }

  @Test
  void rejectsMissingRequiredValues() {
    YamlConfiguration configuration =
        YamlConfiguration.loadConfiguration(new File("src/main/resources/config.yml"));
    configuration.set("ui.update-ticks", null);

    assertThrows(
        IllegalArgumentException.class, () -> ConfigurationValidator.validateMain(configuration));
  }

  @Test
  void rejectsWrongCombatValueTypes() {
    YamlConfiguration configuration =
        YamlConfiguration.loadConfiguration(new File("src/main/resources/config.yml"));
    configuration.set("combat.kill-rewards.amethyst-shard-chance", "thirty-five-percent");

    assertThrows(
        IllegalArgumentException.class, () -> ConfigurationValidator.validateMain(configuration));
  }
}
