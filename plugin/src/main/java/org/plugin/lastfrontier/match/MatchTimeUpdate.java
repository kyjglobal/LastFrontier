package org.plugin.lastfrontier.match;

/** Immutable result of advancing the match clock by one second. */
public record MatchTimeUpdate(
    int elapsedSeconds,
    int remainingSeconds,
    boolean suddenDeath,
    boolean suddenDeathStarted,
    double damagePercent,
    boolean hardLimitReached) {}
