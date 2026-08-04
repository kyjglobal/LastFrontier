package org.plugin.lastfrontier.downed;

import java.util.Locale;

import org.plugin.lastfrontier.ui.UiMessage;
import org.plugin.lastfrontier.ui.UiTextSegment;
import org.plugin.lastfrontier.ui.UiTextTone;

/** Pure formatting for downed action-bar and revive boss-bar displays. */
public final class DownedUiComposer {

  public UiMessage downed(int remainingHealthPercent) {
    return UiMessage.of(
        new UiTextSegment("기절 상태", UiTextTone.LIGHT_RED),
        new UiTextSegment(" | ", UiTextTone.WHITE),
        new UiTextSegment("남은 체력: ", UiTextTone.GRAY),
        new UiTextSegment(
            Math.max(0, Math.min(100, remainingHealthPercent)) + "%", UiTextTone.LIGHT_RED),
        new UiTextSegment(" | ", UiTextTone.WHITE),
        new UiTextSegment("팀원의 구조를 기다리세요", UiTextTone.GRAY));
  }

  public ReviveBossBarView reviveBossBar(int remainingTicks, double progress) {
    double clampedProgress = Math.max(0.0, Math.min(1.0, progress));
    double remainingSeconds = Math.max(0, remainingTicks) / 20.0;
    String title =
        "구조 중... " + String.format(Locale.ROOT, "%.1f", remainingSeconds) + "초 남음";
    return new ReviveBossBarView(title, clampedProgress, clampedProgress >= 0.75);
  }
}
