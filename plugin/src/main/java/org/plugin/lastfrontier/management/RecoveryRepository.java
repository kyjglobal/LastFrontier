package org.plugin.lastfrontier.management;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.Map;
import java.util.UUID;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.plugin.lastfrontier.border.WorldBorderSnapshot;

/** Atomically persists the minimal state needed to roll back an interrupted game. */
final class RecoveryRepository {

  private final File file;

  RecoveryRepository(File file) {
    this.file = file;
  }

  RecoveryState load() {
    if (!file.isFile()) {
      return RecoveryState.empty();
    }
    YamlConfiguration configuration = YamlConfiguration.loadConfiguration(file);
    int version = requiredInteger(configuration, "version");
    if (version != RecoveryState.CURRENT_VERSION) {
      throw new IllegalStateException("Unsupported recovery.yml version: " + version);
    }
    RecoveryState state = RecoveryState.empty();
    Object rawActive = configuration.get("game.active");
    if (!(rawActive instanceof Boolean active)) {
      throw new IllegalStateException("Missing recovery boolean: game.active");
    }
    state.active = active;
    if (state.active) {
      state.sessionId = requiredString(configuration, "game.session-id");
      state.startedAtEpochMillis = configuration.getLong("game.started-at-epoch-millis", -1L);
      if (state.startedAtEpochMillis < 0L) {
        throw new IllegalStateException("Invalid recovery game start timestamp");
      }
      state.worldName = requiredString(configuration, "game.world");
      state.originalBorder = readBorder(configuration);
    }
    readPlayers(configuration.getConfigurationSection("active-players"), state.activePlayers);
    readPlayers(configuration.getConfigurationSection("pending-restores"), state.pendingPlayers);
    if (!state.active && !state.activePlayers.isEmpty()) {
      throw new IllegalStateException("Inactive recovery file contains active player snapshots");
    }
    return state;
  }

  void save(RecoveryState state) {
    if (state.isEmpty()) {
      delete();
      return;
    }
    YamlConfiguration configuration = new YamlConfiguration();
    configuration.set("version", RecoveryState.CURRENT_VERSION);
    configuration.set("game.active", state.active);
    if (state.active) {
      configuration.set("game.session-id", state.sessionId);
      configuration.set("game.started-at-epoch-millis", state.startedAtEpochMillis);
      configuration.set("game.world", state.worldName);
      writeBorder(configuration, state.originalBorder);
    }
    writePlayers(configuration, "active-players", state.activePlayers);
    writePlayers(configuration, "pending-restores", state.pendingPlayers);
    writeAtomically(configuration.saveToString());
  }

  File file() {
    return file;
  }

  private void delete() {
    try {
      Files.deleteIfExists(file.toPath());
      Files.deleteIfExists(temporaryFile().toPath());
    } catch (IOException exception) {
      throw new IllegalStateException("Failed to remove completed recovery file: " + file, exception);
    }
  }

  private void writeAtomically(String contents) {
    File parent = file.getParentFile();
    if (parent != null && !parent.isDirectory() && !parent.mkdirs()) {
      throw new IllegalStateException("Failed to create recovery directory: " + parent);
    }
    File temporary = temporaryFile();
    try {
      Files.writeString(temporary.toPath(), contents, StandardCharsets.UTF_8);
      try {
        Files.move(
            temporary.toPath(),
            file.toPath(),
            StandardCopyOption.ATOMIC_MOVE,
            StandardCopyOption.REPLACE_EXISTING);
      } catch (AtomicMoveNotSupportedException ignored) {
        Files.move(
            temporary.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING);
      }
    } catch (IOException exception) {
      throw new IllegalStateException("Failed to write recovery file atomically: " + file, exception);
    }
  }

  private File temporaryFile() {
    return new File(file.getParentFile(), file.getName() + ".tmp");
  }

  private static void writeBorder(
      YamlConfiguration configuration, WorldBorderSnapshot border) {
    if (border == null) {
      throw new IllegalStateException("Active recovery state has no world border snapshot");
    }
    configuration.set("game.original-border.center-x", border.centerX());
    configuration.set("game.original-border.center-z", border.centerZ());
    configuration.set("game.original-border.size", border.size());
    configuration.set("game.original-border.warning-distance", border.warningDistance());
    configuration.set("game.original-border.warning-time", border.warningTime());
    configuration.set("game.original-border.damage-buffer", border.damageBuffer());
    configuration.set("game.original-border.damage-amount", border.damageAmount());
  }

  private static WorldBorderSnapshot readBorder(ConfigurationSection configuration) {
    String root = "game.original-border.";
    WorldBorderSnapshot result = new WorldBorderSnapshot(
        requiredNumber(configuration, root + "center-x").doubleValue(),
        requiredNumber(configuration, root + "center-z").doubleValue(),
        requiredNumber(configuration, root + "size").doubleValue(),
        requiredInteger(configuration, root + "warning-distance"),
        requiredInteger(configuration, root + "warning-time"),
        requiredNumber(configuration, root + "damage-buffer").doubleValue(),
        requiredNumber(configuration, root + "damage-amount").doubleValue());
    if (!Double.isFinite(result.centerX())
        || !Double.isFinite(result.centerZ())
        || !Double.isFinite(result.size())
        || result.size() <= 0.0
        || result.warningDistance() < 0
        || result.warningTime() < 0
        || !Double.isFinite(result.damageBuffer())
        || result.damageBuffer() < 0.0
        || !Double.isFinite(result.damageAmount())
        || result.damageAmount() < 0.0) {
      throw new IllegalStateException("Invalid original world border in recovery.yml");
    }
    return result;
  }

  private static void writePlayers(
      YamlConfiguration configuration,
      String path,
      Map<UUID, RecoveryPlayerSnapshot> players) {
    for (Map.Entry<UUID, RecoveryPlayerSnapshot> entry : players.entrySet()) {
      ConfigurationSection section =
          configuration.createSection(path + "." + entry.getKey());
      entry.getValue().write(section);
    }
  }

  private static void readPlayers(
      ConfigurationSection section, Map<UUID, RecoveryPlayerSnapshot> destination) {
    if (section == null) {
      return;
    }
    for (String rawUniqueId : section.getKeys(false)) {
      UUID uniqueId;
      try {
        uniqueId = UUID.fromString(rawUniqueId);
      } catch (IllegalArgumentException exception) {
        throw new IllegalStateException("Invalid player UUID in recovery.yml: " + rawUniqueId, exception);
      }
      ConfigurationSection playerSection = section.getConfigurationSection(rawUniqueId);
      if (playerSection == null) {
        throw new IllegalStateException("Recovery player entry is not a section: " + rawUniqueId);
      }
      destination.put(uniqueId, RecoveryPlayerSnapshot.read(playerSection));
    }
  }

  private static String requiredString(ConfigurationSection section, String path) {
    Object value = section.get(path);
    if (!(value instanceof String text) || text.isBlank()) {
      throw new IllegalStateException("Missing recovery string: " + path);
    }
    return text;
  }

  private static Number requiredNumber(ConfigurationSection section, String path) {
    Object value = section.get(path);
    if (!(value instanceof Number number) || !Double.isFinite(number.doubleValue())) {
      throw new IllegalStateException("Missing recovery number: " + path);
    }
    return number;
  }

  private static int requiredInteger(ConfigurationSection section, String path) {
    Number number = requiredNumber(section, path);
    if (number.doubleValue() != Math.rint(number.doubleValue())) {
      throw new IllegalStateException("Recovery value must be an integer: " + path);
    }
    return number.intValue();
  }
}
