package org.plugin.lastfrontier.statistics;

import java.util.UUID;

/** Immutable per-player combat result for one match. */
public record PlayerMatchStatistics(
    UUID playerId,
    String playerName,
    int teamId,
    double damageDealt,
    int eliminations,
    int downs) {}
