package org.plugin.lastfrontier.downed;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ReviveDamagePolicyTest {

  @Test
  void borderDamageDoesNotCancelRevive() {
    assertFalse(ReviveDamagePolicy.cancelsRevive(2.0, true));
  }

  @Test
  void otherPositiveDamageStillCancelsRevive() {
    assertTrue(ReviveDamagePolicy.cancelsRevive(2.0, false));
  }

  @Test
  void zeroDamageDoesNotCancelRevive() {
    assertFalse(ReviveDamagePolicy.cancelsRevive(0.0, false));
  }
}
