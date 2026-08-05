package org.plugin.lastfrontier.message;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Map;
import org.junit.jupiter.api.Test;
import org.plugin.lastfrontier.match.MatchOutcome;

class GameFlowMessagesTest {

  @Test
  void formatsMatchStartTitle() {
    assertEquals("마지막까지 살아남으세요!", GameFlowMessages.startTitle());
    assertEquals("게임이 시작되었습니다", GameFlowMessages.startSubtitle());
  }

  @Test
  void formatsVictoryAndDrawTitles() {
    assertEquals(
        "2팀이 승리하였습니다!",
        GameFlowMessages.resultTitle(MatchOutcome.victory(2, Map.of(2, 1))));
    assertEquals(
        "무승부로 종료되었습니다.",
        GameFlowMessages.resultTitle(MatchOutcome.draw(Map.of())));
    assertEquals("로비로 돌아갑니다.", GameFlowMessages.resultSubtitle());
  }
}
