package org.plugin.lastfrontier.border;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class BorderDamageModelTest {

  private final BorderDamageModel model = new BorderDamageModel();

  @Test
  void insidePlayersTakeNoDamage() {
    assertEquals(0.0, model.damagePercent(1.25, 0.25, 2500, 0));
  }

  @Test
  void eachCurrentSizeQuarterOutsideAddsPointTwentyFivePercent() {
    assertEquals(1.25, model.damagePercent(1.25, 0.25, 100, 24.99));
    assertEquals(1.50, model.damagePercent(1.25, 0.25, 100, 25));
    assertEquals(1.75, model.damagePercent(1.25, 0.25, 100, 50));
  }

  @Test
  void convertsMaximumHealthPercentAndTickIntervalToActualDamage() {
    assertEquals(0.5, model.damageAmount(40, 20, 1.25, 0.25, 2500, 1));
    assertEquals(0.25, model.damageAmount(40, 10, 1.25, 0.25, 2500, 1));
  }
}
