package org.plugin.lastfrontier.world;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import org.bukkit.configuration.file.YamlConfiguration;

/** Atomically stores the next match region so restarts do not reuse a played area. */
final class WorldRotationStateRepository {

  private static final int VERSION = 1;
  private final File file;

  WorldRotationStateRepository(File file) {
    this.file = file;
  }

  WorldRotationState load() {
    if (!file.isFile()) {
      return WorldRotationState.initial();
    }
    YamlConfiguration configuration = YamlConfiguration.loadConfiguration(file);
    int version = requiredInteger(configuration, "version");
    if (version != VERSION) {
      throw new IllegalStateException("Unsupported world-rotation.yml version: " + version);
    }
    return new WorldRotationState(
        requiredInteger(configuration, "generation"),
        requiredInteger(configuration, "next-region-index"));
  }

  void save(WorldRotationState state) {
    YamlConfiguration configuration = new YamlConfiguration();
    configuration.set("version", VERSION);
    configuration.set("generation", state.generation());
    configuration.set("next-region-index", state.nextRegionIndex());
    writeAtomically(configuration.saveToString());
  }

  private void writeAtomically(String contents) {
    File parent = file.getParentFile();
    if (parent != null && !parent.isDirectory() && !parent.mkdirs()) {
      throw new IllegalStateException("Failed to create world rotation directory: " + parent);
    }
    File temporary = new File(parent, file.getName() + ".tmp");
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
      throw new IllegalStateException("Failed to save world rotation state: " + file, exception);
    }
  }

  private static int requiredInteger(YamlConfiguration configuration, String path) {
    Object value = configuration.get(path);
    if (!(value instanceof Number number)
        || !Double.isFinite(number.doubleValue())
        || number.doubleValue() != Math.rint(number.doubleValue())) {
      throw new IllegalStateException("Missing world rotation integer: " + path);
    }
    return number.intValue();
  }
}
