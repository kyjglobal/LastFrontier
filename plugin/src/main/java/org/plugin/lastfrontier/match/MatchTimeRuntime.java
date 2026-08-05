package org.plugin.lastfrontier.match;

/** Pure second-based match clock and sudden-death stage selector. */
public final class MatchTimeRuntime {

  private final MatchTimeSettings settings;
  private int elapsedSeconds;

  public MatchTimeRuntime(MatchTimeSettings settings) {
    this.settings = settings;
  }

  public MatchTimeUpdate advance() {
    elapsedSeconds = Math.min(settings.maximumDurationSeconds(), elapsedSeconds + 1);
    boolean suddenDeath =
        settings.suddenDeathEnabled()
            && elapsedSeconds >= settings.suddenDeathStartSeconds();
    int suddenElapsed = Math.max(0, elapsedSeconds - settings.suddenDeathStartSeconds());
    return new MatchTimeUpdate(
        elapsedSeconds,
        Math.max(0, settings.maximumDurationSeconds() - elapsedSeconds),
        suddenDeath,
        suddenDeath && elapsedSeconds == settings.suddenDeathStartSeconds(),
        suddenDeath ? damagePercentAt(suddenElapsed) : 0.0,
        elapsedSeconds >= settings.maximumDurationSeconds());
  }

  public MatchTimeUpdate snapshot() {
    boolean suddenDeath =
        settings.suddenDeathEnabled()
            && elapsedSeconds >= settings.suddenDeathStartSeconds();
    int suddenElapsed = Math.max(0, elapsedSeconds - settings.suddenDeathStartSeconds());
    return new MatchTimeUpdate(
        elapsedSeconds,
        Math.max(0, settings.maximumDurationSeconds() - elapsedSeconds),
        suddenDeath,
        false,
        suddenDeath ? damagePercentAt(suddenElapsed) : 0.0,
        elapsedSeconds >= settings.maximumDurationSeconds());
  }

  private double damagePercentAt(int suddenElapsedSeconds) {
    double result = 0.0;
    for (SuddenDeathStage stage : settings.stages()) {
      if (stage.elapsedSeconds() > suddenElapsedSeconds) {
        break;
      }
      result = stage.damagePercent();
    }
    return result;
  }
}
