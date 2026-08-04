package org.plugin.lastfrontier.management;

import java.util.Objects;

/** Validates mutable server conditions immediately before a game starts. */
public final class GameStartValidator {

  private final String worldName;
  private final ManagementSettings settings;

  public GameStartValidator(String worldName, ManagementSettings settings) {
    this.worldName = Objects.requireNonNull(worldName, "worldName");
    this.settings = Objects.requireNonNull(settings, "settings");
  }

  public GameStartCheck validate(int onlinePlayers, boolean worldLoaded) {
    if (!worldLoaded) {
      return GameStartCheck.deny("설정된 월드 '" + worldName + "'가 로드되어 있지 않습니다.");
    }
    if (onlinePlayers < settings.minimumPlayers()) {
      return GameStartCheck.deny(
          "최소 참가자는 "
              + settings.minimumPlayers()
              + "명입니다. 현재 온라인: "
              + onlinePlayers
              + "명");
    }
    if (onlinePlayers > settings.maximumPlayers()) {
      return GameStartCheck.deny(
          "최대 참가자는 "
              + settings.maximumPlayers()
              + "명입니다. 현재 온라인: "
              + onlinePlayers
              + "명");
    }
    return GameStartCheck.allow();
  }

  public String worldName() {
    return worldName;
  }
}
