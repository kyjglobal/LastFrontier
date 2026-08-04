package org.plugin.lastfrontier.management;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class GameStartValidatorTest {

  private final GameStartValidator validator =
      new GameStartValidator("world", new ManagementSettings(2, 4, false));

  @Test
  void acceptsBothParticipantBoundaries() {
    assertTrue(validator.validate(2, true).allowed());
    assertTrue(validator.validate(4, true).allowed());
  }

  @Test
  void rejectsMissingWorldAndCountsOutsideTheRange() {
    assertFalse(validator.validate(2, false).allowed());
    assertFalse(validator.validate(1, true).allowed());
    assertFalse(validator.validate(5, true).allowed());
  }
}
