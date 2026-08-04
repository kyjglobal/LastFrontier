package org.plugin.lastfrontier.world;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class WorldRotationStateRepositoryTest {

  @TempDir Path temporaryDirectory;

  @Test
  void missingFileStartsAtTheFirstRegion() {
    WorldRotationStateRepository repository = repository();

    assertEquals(WorldRotationState.initial(), repository.load());
  }

  @Test
  void persistsGenerationAndNextRegion() {
    WorldRotationStateRepository repository = repository();
    repository.save(new WorldRotationState(3, 7));

    assertEquals(new WorldRotationState(3, 7), repository.load());
  }

  private WorldRotationStateRepository repository() {
    return new WorldRotationStateRepository(temporaryDirectory.resolve("world-rotation.yml").toFile());
  }
}
