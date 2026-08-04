package org.plugin.lastfrontier.downed;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.UUID;
import org.junit.jupiter.api.Test;

class ReviveSessionTest {

  @Test
  void damageGraceReanchorsKnockbackMovementUntilItExpires() {
    ReviveSession session =
        new ReviveSession(
            UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), 0, 64, 0);
    session.allowDamageMovement(10);

    for (int update = 1; update <= 5; update++) {
      assertTrue(session.hasDamageMovementGrace());
      session.reanchorAfterDamage(update, 64, -update, 2);
    }

    assertFalse(session.hasDamageMovementGrace());
    assertEquals(5, session.originX());
    assertEquals(-5, session.originZ());
  }

  @Test
  void repeatedDamageExtendsButNeverShortensMovementGrace() {
    ReviveSession session =
        new ReviveSession(
            UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), 0, 64, 0);
    session.allowDamageMovement(10);
    session.reanchorAfterDamage(1, 64, 0, 2);
    session.allowDamageMovement(2);

    for (int update = 0; update < 3; update++) {
      session.reanchorAfterDamage(update, 64, 0, 2);
      assertTrue(session.hasDamageMovementGrace());
    }
    session.reanchorAfterDamage(4, 64, 0, 2);
    assertFalse(session.hasDamageMovementGrace());
  }
}
