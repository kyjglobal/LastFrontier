package org.plugin.lastfrontier.downed;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class DownedUiComposerTest {

  private final DownedUiComposer composer = new DownedUiComposer();

  @Test
  void formatsDownedHealthActionBarWithoutCountdown() {
    assertEquals(
        "기절 상태 | 남은 체력: 60% | 팀원의 구조를 기다리세요",
        composer.downed(60).plainText());
  }

  @Test
  void formatsReviveBossBarWithTenthsAndCompletionColorState() {
    ReviveBossBarView inProgress = composer.reviveBossBar(84, 0.55);
    assertEquals("구조 중... 4.2초 남음", inProgress.title());
    assertEquals(0.55, inProgress.progress());
    assertFalse(inProgress.completing());

    ReviveBossBarView completing = composer.reviveBossBar(20, 0.875);
    assertEquals("구조 중... 1.0초 남음", completing.title());
    assertEquals(0.875, completing.progress());
    assertTrue(completing.completing());
  }
}
