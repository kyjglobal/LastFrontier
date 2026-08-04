package org.plugin.lastfrontier.ui;

import java.util.ArrayList;
import java.util.List;
import org.plugin.lastfrontier.border.BorderPhase;
import org.plugin.lastfrontier.border.BorderUiState;
import org.plugin.lastfrontier.border.BorderZone;
import org.plugin.lastfrontier.match.MatchOutcome;
import org.plugin.lastfrontier.match.MatchOutcomeType;
import org.plugin.lastfrontier.participant.ParticipantState;

/** Pure formatting rules for action bar and sidebar content. */
public final class GameUiComposer {

  public UiFrame compose(
      ParticipantState viewerState,
      int alivePlayers,
      int aliveTeams,
      BorderUiState border,
      MatchOutcome outcome,
      int endDelaySeconds,
      boolean outsideNextBorder,
      boolean outsideCurrentBorder,
      boolean showCurrentBorderWarning) {
    if (outcome.isTerminal()) {
      return resultFrame(alivePlayers, aliveTeams, border, outcome, endDelaySeconds);
    }

    String phaseName = phaseName(border.phase());
    String time = formatDuration(border.remainingSeconds());
    String actionBar;
    if (viewerState == ParticipantState.ELIMINATED
        || viewerState == ParticipantState.SPECTATING) {
      actionBar = "관전 중 | 생존 " + alivePlayers + "명 / " + aliveTeams + "팀";
    } else if (outsideCurrentBorder && showCurrentBorderWarning) {
      actionBar = "[!] 자기장 안으로 진입해야 합니다";
    } else {
      actionBar = borderActionBar(border, outsideNextBorder);
    }

    return new UiFrame(
        actionBar,
        sidebar(alivePlayers, aliveTeams, border, phaseName, time, null));
  }

  public static String formatDuration(long seconds) {
    long safeSeconds = Math.max(0L, seconds);
    return String.format("%02d:%02d", safeSeconds / 60L, safeSeconds % 60L);
  }

  private UiFrame resultFrame(
      int alivePlayers,
      int aliveTeams,
      BorderUiState border,
      MatchOutcome outcome,
      int endDelaySeconds) {
    String result =
        outcome.type() == MatchOutcomeType.VICTORY
            ? outcome.winningTeamId() + "팀 승리"
            : "무승부";
    String actionBar = result + " | " + Math.max(0, endDelaySeconds) + "초 후 게임 종료";
    return new UiFrame(
        actionBar,
        sidebar(
            alivePlayers,
            aliveTeams,
            border,
            phaseName(border.phase()),
            formatDuration(border.remainingSeconds()),
            result));
  }

  private String borderActionBar(BorderUiState border, boolean outsideNextBorder) {
    long currentSize = Math.round(border.currentZone().size());
    long centerX = Math.round(border.currentZone().center().x());
    long centerZ = Math.round(border.currentZone().center().z());
    if (border.phase() == BorderPhase.SHRINKING) {
      long startSize = Math.round(border.stageStartSize());
      long targetSize =
          border.nextZone().map(zone -> Math.round(zone.size())).orElse(currentSize);
      int progress =
          (int) Math.round(Math.max(0.0, Math.min(1.0, 1.0 - border.remainingProgress())) * 100.0);
      return "자기장 크기 : "
          + startSize
          + " / "
          + targetSize
          + " | 자기장 축소 진행률 : "
          + progress
          + "% | 자기장 중앙 : ("
          + centerX
          + ", "
          + centerZ
          + ")";
    }
    if (border.phase() == BorderPhase.COMPLETE || border.nextZone().isEmpty()) {
      return "자기장 크기 : "
          + currentSize
          + " | 최종 자기장 | 자기장 중앙 : ("
          + centerX
          + ", "
          + centerZ
          + ")";
    }
    BorderZone next = border.nextZone().orElseThrow();
    String result =
        "자기장 크기 : "
            + currentSize
            + " | 자기장 축소까지 : "
            + border.remainingSeconds()
            + "초 남음 | 다음 자기장 중앙 : ("
            + Math.round(next.center().x())
            + ", "
            + Math.round(next.center().z())
            + ")";
    return outsideNextBorder ? result + " | 현재 다음 자기장 바깥에 있습니다!" : result;
  }

  private List<String> sidebar(
      int alivePlayers,
      int aliveTeams,
      BorderUiState border,
      String phaseName,
      String time,
      String result) {
    List<String> lines = new ArrayList<>();
    if (result != null) {
      lines.add("결과: " + result);
    }
    lines.add("생존: " + alivePlayers + "명 / " + aliveTeams + "팀");
    lines.add("자기장: " + border.stageNumber() + " / " + border.stageCount());
    lines.add("상태: " + phaseName);
    if (border.phase() != BorderPhase.COMPLETE) {
      lines.add("남은 시간: " + time);
    }
    lines.add("크기: " + Math.round(border.currentZone().size()) + "블록");
    return lines;
  }

  private String phaseName(BorderPhase phase) {
    return switch (phase) {
      case WAITING -> "대기";
      case SHRINKING -> "축소";
      case COMPLETE -> "최종";
    };
  }
}
