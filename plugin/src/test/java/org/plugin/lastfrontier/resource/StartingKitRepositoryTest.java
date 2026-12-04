package org.plugin.lastfrontier.resource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.nio.file.Path;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class StartingKitRepositoryTest {

  @TempDir Path temporaryDirectory;

  @Test
  void emptyRepositoryLoadsExactlyFiftyFourSlots() {
    StartingKitRepository repository = repository();

    assertEquals(54, repository.load().length);
    assertEquals(0, repository.countItems());
  }

  @Test
  void rejectsInventoryWithAnythingOtherThanFiftyFourSlots() {
    StartingKitRepository repository = repository();

    assertThrows(IllegalArgumentException.class, () -> repository.save(new ItemStack[53]));
    assertThrows(IllegalArgumentException.class, () -> repository.save(new ItemStack[55]));
  }

  private StartingKitRepository repository() {
    return new StartingKitRepository(temporaryDirectory.resolve("starting-kit.yml").toFile());
  }
}
