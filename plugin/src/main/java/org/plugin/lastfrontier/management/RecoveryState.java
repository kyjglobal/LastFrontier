package org.plugin.lastfrontier.management;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.plugin.lastfrontier.border.WorldBorderSnapshot;

/** Mutable repository model kept package-private to centralize recovery invariants. */
final class RecoveryState {

  static final int CURRENT_VERSION = 1;

  boolean active;
  String sessionId;
  long startedAtEpochMillis;
  String worldName;
  WorldBorderSnapshot originalBorder;
  final Map<UUID, RecoveryPlayerSnapshot> activePlayers = new LinkedHashMap<>();
  final Map<UUID, RecoveryPlayerSnapshot> pendingPlayers = new LinkedHashMap<>();

  static RecoveryState empty() {
    return new RecoveryState();
  }

  void finishActiveSession() {
    pendingPlayers.putAll(activePlayers);
    activePlayers.clear();
    active = false;
    sessionId = null;
    startedAtEpochMillis = 0L;
    worldName = null;
    originalBorder = null;
  }

  boolean isEmpty() {
    return !active && pendingPlayers.isEmpty();
  }
}
