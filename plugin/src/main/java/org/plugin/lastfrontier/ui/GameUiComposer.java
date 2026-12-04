package org.plugin.lastfrontier.ui;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.plugin.lastfrontier.border.BorderPhase;
import org.plugin.lastfrontier.border.BorderUiState;
import org.plugin.lastfrontier.border.BorderZone;
import org.plugin.lastfrontier.match.MatchOutcome;
import org.plugin.lastfrontier.match.MatchOutcomeType;
import org.plugin.lastfrontier.match.MatchTimeUiState;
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
    return compose(
        viewerState,
        alivePlayers,
        aliveTeams,
        border,
        outcome,
        endDelaySeconds,
        outsideNextBorder,
        outsideCurrentBorder,
        showCurrentBorderWarning,
        MatchTimeUiState.inactive());
  }

  public UiFrame compose(
      ParticipantState viewerState,
      int alivePlayers,
      int aliveTeams,
      BorderUiState border,
      MatchOutcome outcome,
      int endDelaySeconds,
      boolean outsideNextBorder,
      boolean outsideCurrentBorder,
      boolean showCurrentBorderWarning,
      MatchTimeUiState matchTime) {
    if (outcome.isTerminal()) {
      return resultFrame(alivePlayers, aliveTeams, border, outcome, endDelaySeconds);
    }

    String phaseName = matchTime.suddenDeath() ? "서든데스" : phaseName(border.phase());
    String time =
        formatDuration(matchTime.suddenDeath() ? matchTime.remainingSeconds() : border.remainingSeconds());
    UiMessage actionBar;
    Optional<String> centerWarning = Optional.empty();
    if (viewerState == ParticipantState.ELIMINATED
        || viewerState == ParticipantState.SPECTATING) {
      actionBar =
          UiMessage.of(
              gray("관전 중 | 생존 " + alivePlayers + "명 / " + aliveTeams + "팀"));
    } else if (matchTime.suddenDeath()) {
      actionBar = suddenDeathActionBar(matchTime);
    } else {
      actionBar = borderActionBar(border, outsideNextBorder);
      if (outsideCurrentBorder && showCurrentBorderWarning) {
        centerWarning = Optional.of("[!] 자기장안으로 진입해야합니다!");
      }
    }

    return new UiFrame(
        actionBar,
        centerWarning,
        sidebar(alivePlayers, aliveTeams, border, phaseName, time, null));
  }

  private UiMessage suddenDeathActionBar(MatchTimeUiState matchTime) {
    return UiMessage.of(
        darkRed("서든데스"),
        white(" | "),
        gray("경기 종료까지: "),
        lightRed(formatDuration(matchTime.remainingSeconds())),
        white(" | "),
        gray("초당 피해: "),
        lightRed(formatPercent(matchTime.damagePercent()) + "%"));
  }

  private String formatPercent(double value) {
    return value == Math.rint(value)
        ? Long.toString(Math.round(value))
        : String.format("%.1f", value);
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
    UiMessage actionBar =
        UiMessage.of(gold(result + " | " + Math.max(0, endDelaySeconds) + "초 후 로비 복귀"));
    return new UiFrame(
        actionBar,
        Optional.empty(),
        sidebar(
            alivePlayers,
            aliveTeams,
            border,
            phaseName(border.phase()),
            formatDuration(border.remainingSeconds()),
            result));
  }

  private UiMessage borderActionBar(BorderUiState border, boolean outsideNextBorder) {
    long currentSize = Math.round(border.currentZone().size());
    long centerX = Math.round(border.currentZone().center().x());
    long centerZ = Math.round(border.currentZone().center().z());
    if (border.phase() == BorderPhase.SHRINKING) {
      long startSize = Math.round(border.stageStartSize());
      long targetSize =
          border.nextZone().map(zone -> Math.round(zone.size())).orElse(currentSize);
      int progress =
          (int) Math.round(Math.max(0.0, Math.min(1.0, 1.0 - border.remainingProgress())) * 100.0);
      return UiMessage.of(
          gray("자기장 크기: "),
          lightRed(startSize + " / " + targetSize),
          white(" | "),
          gray("자기장 축소 진행률: "),
          lightRed(progress + "%"),
          white(" | "),
          gray("자기장 중앙: "),
          lightRed("(" + centerX + ", " + centerZ + ")"));
    }
    if (border.phase() == BorderPhase.COMPLETE || border.nextZone().isEmpty()) {
      return UiMessage.of(
          gray("자기장 크기: "),
          lightRed(Long.toString(currentSize)),
          white(" | "),
          gray("최종 자기장"),
          white(" | "),
          gray("자기장 중앙: "),
          lightRed("(" + centerX + ", " + centerZ + ")"));
    }
    BorderZone next = border.nextZone().orElseThrow();
    List<UiTextSegment> segments = new ArrayList<>();
    segments.add(gray("자기장 크기: "));
    segments.add(lightRed(Long.toString(currentSize)));
    segments.add(white(" | "));
    segments.add(gray("자기장 축소까지: "));
    segments.add(lightRed(border.remainingSeconds() + "초 남음"));
    segments.add(white(" | "));
    segments.add(gray("다음 자기장 중앙: "));
    segments.add(
        lightRed(
            "("
                + Math.round(next.center().x())
                + ", "
                + Math.round(next.center().z())
                + ")"));
    if (outsideNextBorder) {
      segments.add(white(" | "));
      segments.add(darkRed("현재 다음 자기장 바깥에 있습니다!"));
    }
    return new UiMessage(segments);
  }

  private static UiTextSegment gray(String text) {
    return new UiTextSegment(text, UiTextTone.GRAY);
  }

  private static UiTextSegment lightRed(String text) {
    return new UiTextSegment(text, UiTextTone.LIGHT_RED);
  }

  private static UiTextSegment white(String text) {
    return new UiTextSegment(text, UiTextTone.WHITE);
  }

  private static UiTextSegment darkRed(String text) {
    return new UiTextSegment(text, UiTextTone.DARK_RED);
  }

  private static UiTextSegment gold(String text) {
    return new UiTextSegment(text, UiTextTone.GOLD);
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
    if (border.phase() != BorderPhase.COMPLETE || "서든데스".equals(phaseName)) {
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
