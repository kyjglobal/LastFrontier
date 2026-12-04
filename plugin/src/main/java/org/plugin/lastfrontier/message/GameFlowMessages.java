package org.plugin.lastfrontier.message;

import java.util.Objects;
import org.plugin.lastfrontier.match.MatchOutcome;
import org.plugin.lastfrontier.match.MatchOutcomeType;

/** Plain Korean title text shared by match start and result UI. */
public final class GameFlowMessages {

  private GameFlowMessages() {}

  public static String startTitle() {
    return "게임이 시작되었습니다";
  }

  public static String startSubtitle() {
    return "마지막까지 살아남으세요!";
  }

  public static String resultTitle(MatchOutcome outcome) {
    Objects.requireNonNull(outcome, "outcome");
    return outcome.type() == MatchOutcomeType.VICTORY
        ? outcome.winningTeamId() + "팀이 승리하였습니다!"
        : "무승부로 종료되었습니다.";
  }

  public static String resultSubtitle() {
    return "로비로 돌아갑니다.";
  }
}
