package org.plugin.lastfrontier.downed;

import java.util.Optional;
import java.util.UUID;

/** Mutable runtime state for one downed participant. */
public final class DownedRecord {

  private final UUID targetId;
  private final UUID attackerId;
  private final int maximumTicks;
  private int remainingTicks;

  DownedRecord(UUID targetId, UUID attackerId, int remainingTicks) {
    this.targetId = targetId;
    this.attackerId = attackerId;
    this.maximumTicks = remainingTicks;
    this.remainingTicks = remainingTicks;
  }

  public UUID targetId() {
    return targetId;
  }

  public Optional<UUID> attackerId() {
    return Optional.ofNullable(attackerId);
  }

  public int remainingTicks() {
    return remainingTicks;
  }

  public int maximumTicks() {
    return maximumTicks;
  }

  void advance(int ticks) {
    remainingTicks = Math.max(0, remainingTicks - ticks);
  }
}
