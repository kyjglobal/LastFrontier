package org.plugin.lastfrontier.downed;

import org.plugin.lastfrontier.ui.UiMessage;
import org.plugin.lastfrontier.ui.UiTextSegment;
import org.plugin.lastfrontier.ui.UiTextTone;

/** Pure formatting for downed and revive action-bar overrides. */
public final class DownedUiComposer {

  public UiMessage downed(int remainingSeconds) {
    return UiMessage.of(
        new UiTextSegment("출혈까지: ", UiTextTone.GRAY),
        new UiTextSegment(Math.max(0, remainingSeconds) + "초", UiTextTone.LIGHT_RED),
        new UiTextSegment(" | ", UiTextTone.WHITE),
        new UiTextSegment("팀원의 구조를 기다리세요", UiTextTone.GRAY));
  }

  public UiMessage reviving(int progressPercent, int remainingSeconds) {
    return UiMessage.of(
        new UiTextSegment("구조 중: ", UiTextTone.GRAY),
        new UiTextSegment(Math.max(0, Math.min(100, progressPercent)) + "%", UiTextTone.LIGHT_RED),
        new UiTextSegment(" | ", UiTextTone.WHITE),
        new UiTextSegment("완료까지: ", UiTextTone.GRAY),
        new UiTextSegment(Math.max(0, remainingSeconds) + "초", UiTextTone.LIGHT_RED));
  }
}
