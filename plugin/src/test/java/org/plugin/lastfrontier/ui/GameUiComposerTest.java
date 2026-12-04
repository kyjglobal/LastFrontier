package org.plugin.lastfrontier.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.plugin.lastfrontier.border.BorderPhase;
import org.plugin.lastfrontier.border.BorderPoint;
import org.plugin.lastfrontier.border.BorderUiState;
import org.plugin.lastfrontier.border.BorderZone;
import org.plugin.lastfrontier.match.MatchOutcome;
import org.plugin.lastfrontier.match.MatchTimeUiState;
import org.plugin.lastfrontier.participant.ParticipantState;

class GameUiComposerTest {

  private final GameUiComposer composer = new GameUiComposer();

  @Test
  void formatsDurationsAndClampsNegativeTime() {
    assertEquals("00:00", GameUiComposer.formatDuration(-1));
    assertEquals("00:59", GameUiComposer.formatDuration(59));
    assertEquals("01:00", GameUiComposer.formatDuration(60));
    assertEquals("61:01", GameUiComposer.formatDuration(3661));
  }

  @Test
  void waitingInsideNextBorderShowsRequestedActionBar() {
    UiFrame frame = compose(waitingBorder(), false, false, false);

    assertEquals(
        "자기장 크기: 2500 | 자기장 축소까지: 487초 남음 | 다음 자기장 중앙: (-1002, -1396)",
        frame.actionBar().plainText());
    assertEquals(UiTextTone.GRAY, frame.actionBar().segments().get(0).tone());
    assertEquals(UiTextTone.LIGHT_RED, frame.actionBar().segments().get(1).tone());
    assertTrue(frame.sidebarLines().contains("생존: 7명 / 3팀"));
  }

  @Test
  void waitingOutsideNextBorderAppendsMovementWarning() {
    UiFrame frame = compose(waitingBorder(), true, false, false);

    assertEquals(
        "자기장 크기: 2500 | 자기장 축소까지: 487초 남음 | 다음 자기장 중앙: (-1002, -1396)"
            + " | 현재 다음 자기장 바깥에 있습니다!",
        frame.actionBar().plainText());
    assertEquals(
        UiTextTone.DARK_RED,
        frame.actionBar().segments().get(frame.actionBar().segments().size() - 1).tone());
  }

  @Test
  void shrinkingShowsStartTargetProgressAndMovingCenter() {
    BorderUiState border =
        new BorderUiState(
            1,
            7,
            BorderPhase.SHRINKING,
            64,
            0.45,
            2500.0,
            new BorderZone(new BorderPoint(1639.0, -57.0), 2225.0),
            Optional.of(new BorderZone(new BorderPoint(1700.0, -100.0), 2000.0)));

    UiFrame frame = compose(border, false, false, false);

    assertEquals(
        "자기장 크기: 2500 / 2000 | 자기장 축소 진행률: 55% | 자기장 중앙: (1639, -57)",
        frame.actionBar().plainText());
  }

  @Test
  void currentBorderDangerWarningUsesSeparateCenterTitleWithoutReplacingActionBar() {
    BorderUiState border =
        new BorderUiState(
            1,
            7,
            BorderPhase.SHRINKING,
            64,
            0.45,
            2500.0,
            new BorderZone(new BorderPoint(1639.0, -57.0), 2225.0),
            Optional.of(new BorderZone(new BorderPoint(1700.0, -100.0), 2000.0)));

    UiFrame warning = compose(border, false, true, true);
    UiFrame details = compose(border, false, true, false);

    assertEquals(
        "자기장 크기: 2500 / 2000 | 자기장 축소 진행률: 55% | 자기장 중앙: (1639, -57)",
        warning.actionBar().plainText());
    assertEquals("[!] 자기장안으로 진입해야합니다!", warning.centerWarning().orElseThrow());
    assertTrue(details.actionBar().plainText().contains("자기장 축소 진행률: 55%"));
    assertTrue(details.centerWarning().isEmpty());
  }

  @Test
  void spectatorsKeepSpectatorInformationAndNeverReceiveDangerText() {
    UiFrame frame =
        composer.compose(
            ParticipantState.SPECTATING,
            4,
            2,
            waitingBorder(),
            MatchOutcome.inProgress(Map.of(1, 2, 2, 2)),
            10,
            true,
            true,
            true);

    assertEquals("관전 중 | 생존 4명 / 2팀", frame.actionBar().plainText());
    assertTrue(frame.centerWarning().isEmpty());
  }

  @Test
  void finalBorderAndVictoryUseActionBarOnlyStates() {
    BorderUiState border =
        new BorderUiState(
            7,
            7,
            BorderPhase.COMPLETE,
            0,
            1.0,
            10.0,
            new BorderZone(new BorderPoint(10.0, 20.0), 10.0),
            Optional.empty());

    UiFrame finalFrame = compose(border, false, false, false);
    UiFrame victory =
        composer.compose(
            ParticipantState.ALIVE,
            1,
            1,
            border,
            MatchOutcome.victory(2, Map.of(2, 1)),
            10,
            false,
            false,
            false);

    assertEquals("자기장 크기: 10 | 최종 자기장 | 자기장 중앙: (10, 20)", finalFrame.actionBar().plainText());
    assertEquals("2팀 승리 | 10초 후 로비 복귀", victory.actionBar().plainText());
  }

  @Test
  void suddenDeathOverridesBorderDetailsAndShowsHardLimitCountdown() {
    UiFrame frame =
        composer.compose(
            ParticipantState.ALIVE,
            4,
            2,
            waitingBorder(),
            MatchOutcome.inProgress(Map.of(1, 2, 2, 2)),
            10,
            true,
            true,
            true,
            new MatchTimeUiState(true, 92, 5.0));

    assertEquals(
        "서든데스 | 경기 종료까지: 01:32 | 초당 피해: 5%",
        frame.actionBar().plainText());
    assertTrue(frame.centerWarning().isEmpty());
    assertTrue(frame.sidebarLines().contains("상태: 서든데스"));
    assertTrue(frame.sidebarLines().contains("남은 시간: 01:32"));
  }

  private UiFrame compose(
      BorderUiState border,
      boolean outsideNextBorder,
      boolean outsideCurrentBorder,
      boolean showCurrentBorderWarning) {
    return composer.compose(
        ParticipantState.ALIVE,
        7,
        3,
        border,
        MatchOutcome.inProgress(Map.of(1, 3, 2, 2, 3, 2)),
        10,
        outsideNextBorder,
        outsideCurrentBorder,
        showCurrentBorderWarning);
  }

  private BorderUiState waitingBorder() {
    return new BorderUiState(
        1,
        7,
        BorderPhase.WAITING,
        487,
        0.8,
        2500.0,
        new BorderZone(new BorderPoint(100.0, 200.0), 2500.0),
        Optional.of(new BorderZone(new BorderPoint(-1002.0, -1396.0), 2000.0)));
  }
}
