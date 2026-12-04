package org.plugin.lastfrontier.management;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.File;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

class PluginPermissionTest {

  @Test
  void administratorPermissionDefaultsToOperatorsOnly() {
    YamlConfiguration plugin =
        YamlConfiguration.loadConfiguration(new File("src/main/resources/plugin.yml"));

    assertEquals("lastfrontier.admin", plugin.getString("commands.lf.permission"));
    assertEquals("op", plugin.getString("permissions.lastfrontier.admin.default"));
  }
}
