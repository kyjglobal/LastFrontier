package org.plugin.lastfrontier.combat;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Random;
import org.junit.jupiter.api.Test;

class CombatRulesTest {

  private final CombatRules rules =
      new CombatRules(new CombatSettings(0.5, 2.0, 1, 3, 0.35));

  @Test
  void halvesDamageWithoutPlayerAttackerAndKeepsPlayerDamage() {
    assertEquals(5.0, rules.adjustedDamage(10.0, false));
    assertEquals(10.0, rules.adjustedDamage(10.0, true));
  }

  @Test
  void alwaysRollsOneToThreeGunpowder() {
    assertEquals(1, rules.rollReward(new FixedRandom(0, 1.0)).gunpowder());
    assertEquals(3, rules.rollReward(new FixedRandom(2, 1.0)).gunpowder());
  }

  @Test
  void grantsOneAmethystShardOnlyBelowThirtyFivePercent() {
    assertEquals(1, rules.rollReward(new FixedRandom(0, 0.349999)).amethystShards());
    assertEquals(0, rules.rollReward(new FixedRandom(0, 0.35)).amethystShards());
  }

  private static final class FixedRandom extends Random {

    private final int integer;
    private final double decimal;

    private FixedRandom(int integer, double decimal) {
      this.integer = integer;
      this.decimal = decimal;
    }

    @Override
    public int nextInt(int bound) {
      return integer;
    }

    @Override
    public double nextDouble() {
      return decimal;
    }
  }
}
