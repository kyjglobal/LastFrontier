package org.plugin.lastfrontier.management;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.util.UUID;
import org.bukkit.GameMode;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.plugin.lastfrontier.border.WorldBorderSnapshot;

class RecoveryRepositoryTest {

  @TempDir File temporaryDirectory;

  @Test
  void roundTripsAnActiveRecoveryPointAndDeletesItWhenComplete() {
    File file = new File(temporaryDirectory, "recovery.yml");
    RecoveryRepository repository = new RecoveryRepository(file);
    RecoveryState state = RecoveryState.empty();
    state.active = true;
    state.sessionId = "session-123";
    state.startedAtEpochMillis = 123_456L;
    state.worldName = "world";
    state.originalBorder = new WorldBorderSnapshot(1.0, 2.0, 3000.0, 5, 15, 5.0, 0.2);

    repository.save(state);
    RecoveryState loaded = repository.load();

    assertTrue(loaded.active);
    assertEquals("session-123", loaded.sessionId);
    assertEquals("world", loaded.worldName);
    assertEquals(state.originalBorder, loaded.originalBorder);

    loaded.finishActiveSession();
    repository.save(loaded);
    assertFalse(file.exists());
  }

  @Test
  void retainsOfflinePlayerSnapshotsUntilTheyCanBeRestored() {
    File file = new File(temporaryDirectory, "recovery.yml");
    RecoveryRepository repository = new RecoveryRepository(file);
    RecoveryState state = RecoveryState.empty();
    UUID uniqueId = UUID.randomUUID();
    state.pendingPlayers.put(uniqueId, emptySnapshot());

    repository.save(state);
    YamlConfiguration saved = YamlConfiguration.loadConfiguration(file);
    assertEquals(
        20.0,
        saved.getDouble("pending-restores." + uniqueId + ".maximum-health-base"));
    RecoveryState loaded = repository.load();

    assertEquals(1, loaded.pendingPlayers.size());
    assertTrue(loaded.pendingPlayers.containsKey(uniqueId));
    assertTrue(file.isFile());
  }

  @Test
  void loadsLegacyPlayerSnapshotsWithoutMaximumHealthBase() throws IOException {
    File file = new File(temporaryDirectory, "recovery.yml");
    RecoveryRepository repository = new RecoveryRepository(file);
    RecoveryState state = RecoveryState.empty();
    UUID uniqueId = UUID.randomUUID();
    state.pendingPlayers.put(uniqueId, emptySnapshot());
    repository.save(state);
    YamlConfiguration legacy = YamlConfiguration.loadConfiguration(file);
    legacy.set("pending-restores." + uniqueId + ".maximum-health-base", null);
    legacy.save(file);

    RecoveryState loaded = repository.load();

    assertTrue(loaded.pendingPlayers.containsKey(uniqueId));
  }

  @Test
  void rejectsUnknownRecoveryFileVersions(@TempDir File corruptDirectory) throws IOException {
    File file = new File(corruptDirectory, "recovery.yml");
    YamlConfiguration configuration = new YamlConfiguration();
    configuration.set("version", 999);
    configuration.save(file);

    RecoveryRepository repository = new RecoveryRepository(file);

    assertThrows(IllegalStateException.class, repository::load);
  }

  private RecoveryPlayerSnapshot emptySnapshot() {
    return new RecoveryPlayerSnapshot(
        "player",
        "world",
        1.0,
        64.0,
        2.0,
        0.0F,
        0.0F,
        GameMode.SURVIVAL,
        new ItemStack[36],
        new ItemStack[4],
        new ItemStack[1],
        5,
        0.5F,
        100,
        20.0,
        20.0,
        20,
        5.0F,
        false,
        false);
  }
}
