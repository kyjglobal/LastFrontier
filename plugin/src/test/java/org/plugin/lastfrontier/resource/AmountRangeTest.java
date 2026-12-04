package org.plugin.lastfrontier.resource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.Random;
import org.junit.jupiter.api.Test;

class AmountRangeTest {

  @Test
  void rollsBothInclusiveBounds() {
    AmountRange range = new AmountRange(3, 7);

    assertEquals(3, range.roll(new FixedRandom(0)));
    assertEquals(7, range.roll(new FixedRandom(4)));
  }

  @Test
  void rejectsInvalidOrOversizedRanges() {
    assertThrows(IllegalArgumentException.class, () -> new AmountRange(-1, 1));
    assertThrows(IllegalArgumentException.class, () -> new AmountRange(5, 4));
    assertThrows(IllegalArgumentException.class, () -> new AmountRange(1, 65));
  }

  private static final class FixedRandom extends Random {
    private final int value;

    private FixedRandom(int value) {
      this.value = value;
    }

    @Override
    public int nextInt(int bound) {
      return value;
    }
  }
}
