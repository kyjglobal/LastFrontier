package org.plugin.lastfrontier.match;

/** Reports whether an elimination changed state and the resulting match outcome. */
public record EliminationResult(boolean changed, MatchOutcome outcome) {}
