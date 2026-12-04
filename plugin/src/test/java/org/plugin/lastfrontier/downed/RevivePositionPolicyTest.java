package org.plugin.lastfrontier.downed;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class RevivePositionPolicyTest {

  @Test
  void exactTwoBlockTargetRangeRemainsValid() {
    assertTrue(RevivePositionPolicy.withinTargetRange(4.0, 2.0));
  }

  @Test
  void knockbackBeyondTargetRangeCancelsRevive() {
    assertFalse(RevivePositionPolicy.withinTargetRange(4.01, 2.0));
  }

  @Test
  void knockbackBeyondQuarterBlockOriginMovementCancelsRevive() {
    assertTrue(RevivePositionPolicy.withinOriginMovement(0, 64, 0, 0.25, 64, 0, 0.0625));
    assertFalse(RevivePositionPolicy.withinOriginMovement(0, 64, 0, 0.26, 64, 0, 0.0625));
  }
}
