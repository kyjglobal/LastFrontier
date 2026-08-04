package org.plugin.lastfrontier.ui;

import java.util.ArrayList;
import java.util.List;
import org.plugin.lastfrontier.border.BorderPhase;
import org.plugin.lastfrontier.border.BorderUiState;
import org.plugin.lastfrontier.match.MatchOutcome;
import org.plugin.lastfrontier.match.MatchOutcomeType;
import org.plugin.lastfrontier.participant.ParticipantState;

/** Pure formatting rules for action bar, boss bar and sidebar content. */
public final class GameUiComposer {

  public UiFrame compose(
      ParticipantState viewerState,
      int alivePlayers,
      int aliveTeams,
      BorderUiState border,
      MatchOutcome outcome,
      int endDelaySeconds,
      boolean outsideNextBorder) {
    if (outcome.isTerminal()) {
      return resultFrame(alivePlayers, aliveTeams, border, outcome, endDelaySeconds);
    }

    String phaseName = phaseName(border.phase());
    String time = formatDuration(border.remainingSeconds());
    String bossTitle =
        switch (border.phase()) {
          case WAITING -> "자기장 축소까지 " + time;
          case SHRINKING -> "자기장 축소 중 " + time;
          case COMPLETE -> "최종 자기장";
        };
    UiBossTone tone =
        switch (border.phase()) {
          case WAITING -> UiBossTone.WAITING;
          case SHRINKING -> UiBossTone.SHRINKING;
          case COMPLETE -> UiBossTone.COMPLETE;
        };
    String actionBar;
    if (viewerState == ParticipantState.ELIMINATED
        || viewerState == ParticipantState.SPECTATING) {
      actionBar = "관전 중 | 생존 " + alivePlayers + "명 / " + aliveTeams + "팀";
    } else if (outsideNextBorder && border.nextZone().isPresent()) {
      actionBar = "⚠ 다음 자기장 밖입니다 | 안전 구역으로 이동하세요";
    } else {
      actionBar =
          "자기장 "
              + border.stageNumber()
              + "/"
              + border.stageCount()
              + " | "
              + phaseName
              + (border.phase() == BorderPhase.COMPLETE ? "" : " " + time);
    }

    return new UiFrame(
        actionBar,
        bossTitle,
        border.remainingProgress(),
        tone,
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
        result,
        1.0,
        UiBossTone.RESULT,
        sidebar(
            alivePlayers,
            aliveTeams,
            border,
            phaseName(border.phase()),
            formatDuration(border.remainingSeconds()),
            result));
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
