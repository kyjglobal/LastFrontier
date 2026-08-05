package org.plugin.lastfrontier.participant;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.bukkit.GameMode;
import org.junit.jupiter.api.Test;

class ParticipantGameModePolicyTest {

  @Test
  void lobbyAlwaysUsesAdventureMode() {
    assertEquals(GameMode.ADVENTURE, ParticipantGameModePolicy.lobbyMode());
  }

  @Test
  void activeMatchStatesUseSurvivalMode() {
    assertEquals(
        GameMode.SURVIVAL, ParticipantGameModePolicy.matchMode(ParticipantState.ALIVE));
    assertEquals(
        GameMode.SURVIVAL, ParticipantGameModePolicy.matchMode(ParticipantState.DOWNED));
  }

  @Test
  void inactiveMatchStatesUseSpectatorMode() {
    assertEquals(
        GameMode.SPECTATOR, ParticipantGameModePolicy.matchMode(ParticipantState.ELIMINATED));
    assertEquals(
        GameMode.SPECTATOR, ParticipantGameModePolicy.matchMode(ParticipantState.SPECTATING));
  }
}
