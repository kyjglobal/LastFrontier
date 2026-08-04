package org.plugin.lastfrontier.resource;

import java.util.Objects;
import java.util.Random;

/** Inclusive item amount range shared by supply and block drop rules. */
public record AmountRange(int minimum, int maximum) {

  public AmountRange {
    if (minimum < 0 || maximum < minimum || maximum > 64) {
      throw new IllegalArgumentException("item amount range must be ordered between 0 and 64");
    }
  }

  public int roll(Random random) {
    Objects.requireNonNull(random, "random");
    return minimum + random.nextInt(maximum - minimum + 1);
  }
}
