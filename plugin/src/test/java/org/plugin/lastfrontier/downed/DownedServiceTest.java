package org.plugin.lastfrontier.downed;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.UUID;
import org.junit.jupiter.api.Test;

class DownedServiceTest {

  private static final UUID WORLD_ID = UUID.randomUUID();

  @Test
  void accumulatedDownedDamageDepletesHealthAfterExactlySixtySeconds() {
    DownedService service = service();
    UUID target = UUID.randomUUID();
    service.putDown(target, UUID.randomUUID());

    assertEquals(1.0, service.healthRatioCeiling(target));
    for (int tick = 0; tick < 300; tick++) {
      assertTrue(service.advance().depleted().isEmpty());
    }
    assertEquals(0.5, service.healthRatioCeiling(target), 1.0E-9);

    for (int tick = 300; tick < 599; tick++) {
      assertTrue(service.advance().depleted().isEmpty());
    }

    DownedTickResult result = service.advance();

    assertEquals(java.util.List.of(target), result.depleted());
    assertEquals(0.0, service.healthRatioCeiling(target));
    assertFalse(service.isDowned(target));
  }

  @Test
  void reviveCompletesAfterExactlyFiveSeconds() {
    DownedService service = service();
    UUID target = UUID.randomUUID();
    UUID reviver = UUID.randomUUID();
    service.putDown(target, UUID.randomUUID());
    assertTrue(service.startRevive(reviver, target, WORLD_ID, 0, 64, 0));

    assertEquals(0.0, service.reviveProgress(target));
    assertEquals(100, service.reviveRemainingTicks(target));

    for (int tick = 0; tick < 49; tick++) {
      assertTrue(service.advance().revived().isEmpty());
    }

    assertEquals(0.98, service.reviveProgress(target));
    assertEquals(2, service.reviveRemainingTicks(target));

    DownedTickResult result = service.advance();

    assertEquals(java.util.List.of(new ReviveCompletion(reviver, target)), result.revived());
    assertFalse(service.isDowned(target));
  }

  @Test
  void activeRevivePausesDownedDamageUntilReviveCompletes() {
    DownedService service = service();
    UUID target = UUID.randomUUID();
    UUID reviver = UUID.randomUUID();
    service.putDown(target, UUID.randomUUID());

    for (int tick = 0; tick < 100; tick++) {
      service.advance();
    }
    assertEquals(5.0 / 6.0, service.healthRatioCeiling(target), 1.0E-9);

    assertTrue(service.startRevive(reviver, target, WORLD_ID, 0, 64, 0));
    for (int tick = 0; tick < 49; tick++) {
      assertTrue(service.advance().revived().isEmpty());
      assertEquals(5.0 / 6.0, service.healthRatioCeiling(target), 1.0E-9);
    }

    assertEquals(
        java.util.List.of(new ReviveCompletion(reviver, target)), service.advance().revived());
    assertFalse(service.isDowned(target));
  }

  @Test
  void cancelledReviveResumesDownedDamageFromPausedHealth() {
    DownedService service = service();
    UUID target = UUID.randomUUID();
    UUID reviver = UUID.randomUUID();
    service.putDown(target, null);

    for (int tick = 0; tick < 100; tick++) {
      service.advance();
    }
    assertTrue(service.startRevive(reviver, target, WORLD_ID, 0, 64, 0));
    for (int tick = 0; tick < 20; tick++) {
      service.advance();
    }
    assertTrue(service.cancelReviveFor(target));
    service.advance();

    assertEquals(49.9 / 60.0, service.healthRatioCeiling(target), 1.0E-9);
  }

  @Test
  void playerCanBeRevivedAndDownedAgainRepeatedly() {
    DownedService service = service();
    UUID target = UUID.randomUUID();
    UUID reviver = UUID.randomUUID();

    for (int cycle = 0; cycle < 2; cycle++) {
      assertTrue(service.putDown(target, UUID.randomUUID()));
      assertTrue(service.startRevive(reviver, target, WORLD_ID, 0, 64, 0));
      for (int tick = 0; tick < 49; tick++) {
        assertTrue(service.advance().revived().isEmpty());
      }
      assertEquals(
          java.util.List.of(new ReviveCompletion(reviver, target)), service.advance().revived());
      assertFalse(service.isDowned(target));
    }
  }

  @Test
  void eachAdditionalDownIncreasesDamageToThirtySecondMinimumSurvival() {
    DownedService service = service();
    UUID target = UUID.randomUUID();
    int[] expectedSeconds = {60, 50, 40, 30, 30, 30, 30};

    for (int index = 0; index < expectedSeconds.length; index++) {
      assertTrue(service.putDown(target, null));
      assertEquals(index + 1, service.downedStack(target));
      assertEquals(expectedSeconds[index], service.survivalSeconds(target));
      service.removeDowned(target);
    }

    service.clear();
    assertEquals(0, service.downedStack(target));
    assertTrue(service.putDown(target, null));
    assertEquals(60, service.survivalSeconds(target));
  }

  @Test
  void stackedDownedDamageUsesItsReducedSurvivalTarget() {
    DownedService service = service();
    UUID target = UUID.randomUUID();
    service.putDown(target, null);
    service.removeDowned(target);
    service.putDown(target, null);

    assertFalse(service.putDown(target, null));
    assertEquals(2, service.downedStack(target));
    assertEquals(50, service.survivalSeconds(target));

    for (int tick = 0; tick < 250; tick++) {
      assertTrue(service.advance().depleted().isEmpty());
    }
    assertEquals(0.5, service.healthRatioCeiling(target), 1.0E-9);

    for (int tick = 250; tick < 499; tick++) {
      assertTrue(service.advance().depleted().isEmpty());
    }
    assertEquals(java.util.List.of(target), service.advance().depleted());
  }

  @Test
  void onePlayerCannotReviveTwoTargetsAndCancellationPreservesDownedState() {
    DownedService service = service();
    UUID first = UUID.randomUUID();
    UUID second = UUID.randomUUID();
    UUID reviver = UUID.randomUUID();
    service.putDown(first, null);
    service.putDown(second, null);

    assertTrue(service.startRevive(reviver, first, WORLD_ID, 0, 64, 0));
    assertFalse(service.startRevive(reviver, second, WORLD_ID, 0, 64, 0));
    assertTrue(service.cancelReviveFor(reviver));
    assertTrue(service.isDowned(first));
    assertTrue(service.isDowned(second));
  }

  @Test
  void damageMovementGraceAppliesToEitherReviveParticipant() {
    DownedService service = service();
    UUID target = UUID.randomUUID();
    UUID reviver = UUID.randomUUID();
    service.putDown(target, null);
    assertTrue(service.startRevive(reviver, target, WORLD_ID, 0, 64, 0));

    assertTrue(service.allowReviveDamageMovement(target, 10));
    assertTrue(service.allowReviveDamageMovement(reviver, 10));
    assertTrue(service.reviveForTarget(target).orElseThrow().hasDamageMovementGrace());
    assertFalse(service.allowReviveDamageMovement(UUID.randomUUID(), 10));
  }

  private DownedService service() {
    return new DownedService(new DownedSettings(60, 10, 30, 5, 2.0, 0.30, 0.20, 2));
  }
}
