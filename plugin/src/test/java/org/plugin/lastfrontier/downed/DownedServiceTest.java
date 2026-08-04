package org.plugin.lastfrontier.downed;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.UUID;
import org.junit.jupiter.api.Test;

class DownedServiceTest {

  private static final UUID WORLD_ID = UUID.randomUUID();

  @Test
  void bleedoutExpiresAfterExactlySixtySeconds() {
    DownedService service = service();
    UUID target = UUID.randomUUID();
    service.putDown(target, UUID.randomUUID());

    assertEquals(1.0, service.remainingHealthRatio(target));
    for (int tick = 0; tick < 300; tick++) {
      assertTrue(service.advance().bledOut().isEmpty());
    }
    assertEquals(0.5, service.remainingHealthRatio(target));

    for (int tick = 300; tick < 599; tick++) {
      assertTrue(service.advance().bledOut().isEmpty());
    }
    assertEquals(1, service.remainingSeconds(target));

    DownedTickResult result = service.advance();

    assertEquals(java.util.List.of(target), result.bledOut());
    assertEquals(0.0, service.remainingHealthRatio(target));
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
  void activeRevivePausesBleedoutUntilReviveCompletes() {
    DownedService service = service();
    UUID target = UUID.randomUUID();
    UUID reviver = UUID.randomUUID();
    service.putDown(target, UUID.randomUUID());

    for (int tick = 0; tick < 100; tick++) {
      service.advance();
    }
    assertEquals(50, service.remainingSeconds(target));
    assertEquals(5.0 / 6.0, service.remainingHealthRatio(target), 1.0E-9);

    assertTrue(service.startRevive(reviver, target, WORLD_ID, 0, 64, 0));
    for (int tick = 0; tick < 49; tick++) {
      assertTrue(service.advance().revived().isEmpty());
      assertEquals(50, service.remainingSeconds(target));
      assertEquals(5.0 / 6.0, service.remainingHealthRatio(target), 1.0E-9);
    }

    assertEquals(
        java.util.List.of(new ReviveCompletion(reviver, target)), service.advance().revived());
    assertFalse(service.isDowned(target));
  }

  @Test
  void cancelledReviveResumesBleedoutFromPausedHealth() {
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
    assertEquals(50, service.remainingSeconds(target));

    assertTrue(service.cancelReviveFor(target));
    service.advance();

    assertEquals(49.9 / 60.0, service.remainingHealthRatio(target), 1.0E-9);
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
  void onePlayerCannotReviveTwoTargetsAndCancellationPreservesBleedout() {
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

  private DownedService service() {
    return new DownedService(new DownedSettings(60, 5, 2.0, 0.30, 0.20, 2));
  }
}
