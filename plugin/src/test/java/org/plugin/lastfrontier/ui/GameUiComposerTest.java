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
  void waitingFrameShowsCountdownAndCommonMatchData() {
    UiFrame frame =
        composer.compose(
            ParticipantState.ALIVE,
            7,
            3,
            border(BorderPhase.WAITING, 125, 0.5),
            MatchOutcome.inProgress(Map.of(1, 3, 2, 2, 3, 2)),
            10,
            false);

    assertEquals("자기장 축소까지 02:05", frame.bossTitle());
    assertEquals(UiBossTone.WAITING, frame.bossTone());
    assertEquals(0.5, frame.bossProgress());
    assertTrue(frame.actionBar().contains("자기장 2/7"));
    assertTrue(frame.sidebarLines().contains("생존: 7명 / 3팀"));
  }

  @Test
  void onlyAliveViewerOutsideNextBorderGetsMovementWarning() {
    UiFrame alive =
        composer.compose(
            ParticipantState.ALIVE,
            4,
            2,
            border(BorderPhase.SHRINKING, 20, 0.25),
            MatchOutcome.inProgress(Map.of(1, 2, 2, 2)),
            10,
            true);
    UiFrame spectator =
        composer.compose(
            ParticipantState.SPECTATING,
            4,
            2,
            border(BorderPhase.SHRINKING, 20, 0.25),
            MatchOutcome.inProgress(Map.of(1, 2, 2, 2)),
            10,
            true);

    assertTrue(alive.actionBar().contains("다음 자기장 밖"));
    assertTrue(spectator.actionBar().startsWith("관전 중"));
    assertEquals(UiBossTone.SHRINKING, alive.bossTone());
  }

  @Test
  void finalBorderAndVictoryUseDedicatedDisplayStates() {
    UiFrame finalFrame =
        composer.compose(
            ParticipantState.ALIVE,
            1,
            1,
            border(BorderPhase.COMPLETE, 0, 2.0),
            MatchOutcome.inProgress(Map.of(2, 1)),
            10,
            false);
    UiFrame victory =
        composer.compose(
            ParticipantState.ALIVE,
            1,
            1,
            border(BorderPhase.COMPLETE, 0, 1.0),
            MatchOutcome.victory(2, Map.of(2, 1)),
            10,
            false);

    assertEquals("최종 자기장", finalFrame.bossTitle());
    assertEquals(UiBossTone.COMPLETE, finalFrame.bossTone());
    assertEquals(1.0, finalFrame.bossProgress());
    assertEquals("2팀 승리", victory.bossTitle());
    assertEquals(UiBossTone.RESULT, victory.bossTone());
    assertTrue(victory.actionBar().contains("10초 후"));
  }

  private BorderUiState border(BorderPhase phase, long seconds, double progress) {
    return new BorderUiState(
        2,
        7,
        phase,
        seconds,
        progress,
        new BorderZone(new BorderPoint(0.0, 0.0), 1000.0),
        phase == BorderPhase.COMPLETE
            ? Optional.empty()
            : Optional.of(new BorderZone(new BorderPoint(50.0, -50.0), 500.0)));
  }
}
