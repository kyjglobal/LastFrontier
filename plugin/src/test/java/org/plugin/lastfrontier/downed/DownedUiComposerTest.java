package org.plugin.lastfrontier.downed;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class DownedUiComposerTest {

  private final DownedUiComposer composer = new DownedUiComposer();

  @Test
  void formatsBleedoutAndReviveProgress() {
    assertEquals(
        "출혈까지: 60초 | 팀원의 구조를 기다리세요", composer.downed(60).plainText());
    assertEquals("구조 중: 55% | 완료까지: 4초", composer.reviving(55, 4).plainText());
  }
}
