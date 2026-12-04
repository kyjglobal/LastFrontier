package org.plugin.lastfrontier.loot;

import java.util.Objects;

/** Keeps the physical label and virtual inventory title identical. */
final class LootCrateNames {

  private LootCrateNames() {}

  static String itemLabel(String playerName) {
    String name = Objects.requireNonNull(playerName, "playerName").trim();
    if (name.isEmpty()) {
      throw new IllegalArgumentException("playerName must not be blank");
    }
    return name + "의 아이템";
  }
}
