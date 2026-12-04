package org.plugin.lastfrontier.compass;

import java.util.Arrays;
import java.util.Optional;

/** Selectable compass targets and their slots in the compass menu. */
public enum CompassMenuOption {
  BORDER(0, "자기장"),
  SUPPLY(1, "보급상자");

  private final int slot;
  private final String targetLabel;

  CompassMenuOption(int slot, String targetLabel) {
    this.slot = slot;
    this.targetLabel = targetLabel;
  }

  public int slot() {
    return slot;
  }

  public String targetLabel() {
    return targetLabel;
  }

  public static Optional<CompassMenuOption> fromRawSlot(int rawSlot) {
    return Arrays.stream(values()).filter(option -> option.slot == rawSlot).findFirst();
  }
}
