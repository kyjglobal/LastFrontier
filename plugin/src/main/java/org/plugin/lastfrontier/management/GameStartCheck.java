package org.plugin.lastfrontier.management;

import java.util.Objects;

/** User-facing result of the side-effect-free game start preflight. */
public record GameStartCheck(boolean allowed, String reason) {

  public GameStartCheck {
    reason = Objects.requireNonNull(reason, "reason");
    if (allowed && !reason.isEmpty()) {
      throw new IllegalArgumentException("an allowed start check must not contain a denial reason");
    }
    if (!allowed && reason.isBlank()) {
      throw new IllegalArgumentException("a denied start check must contain a reason");
    }
  }

  public static GameStartCheck allow() {
    return new GameStartCheck(true, "");
  }

  public static GameStartCheck deny(String reason) {
    return new GameStartCheck(false, reason);
  }
}
