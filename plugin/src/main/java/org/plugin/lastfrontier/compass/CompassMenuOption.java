package org.plugin.lastfrontier.compass;

import java.util.Arrays;
import java.util.Optional;

/** Selectable compass targets and their slots in the compass menu. */
public enum CompassMenuOption {
  BORDER(0),
  SUPPLY(1);

  private final int slot;

  CompassMenuOption(int slot) {
    this.slot = slot;
  }

  public int slot() {
    return slot;
  }

  public static Optional<CompassMenuOption> fromRawSlot(int rawSlot) {
    return Arrays.stream(values()).filter(option -> option.slot == rawSlot).findFirst();
  }
}
