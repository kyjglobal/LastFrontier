package org.plugin.lastfrontier.lobby;

import java.util.UUID;

/** Read-only lobby participant data used by menus and diagnostics. */
public record LobbyParticipantView(
    UUID uniqueId,
    String playerName,
    LobbyParticipantState state,
    Integer selectedTeamId) {}
