package org.plugin.lastfrontier.participant;

import java.util.Objects;
import org.bukkit.GameMode;

/** Defines the server-wide lobby and active-match game-mode rules. */
public final class ParticipantGameModePolicy {

  private ParticipantGameModePolicy() {}

  public static GameMode lobbyMode() {
    return GameMode.ADVENTURE;
  }

  public static GameMode matchMode(ParticipantState state) {
    return switch (Objects.requireNonNull(state, "state")) {
      case ALIVE, DOWNED -> GameMode.SURVIVAL;
      case ELIMINATED, SPECTATING -> GameMode.SPECTATOR;
    };
  }
}
