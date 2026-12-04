package org.plugin.lastfrontier.downed;

import java.util.Optional;
import java.util.UUID;

/** Mutable runtime state for one downed participant. */
public final class DownedRecord {

  private final UUID targetId;
  private final UUID attackerId;
  private final int survivalSeconds;
  private double accumulatedDamageRatio;

  DownedRecord(UUID targetId, UUID attackerId, int survivalSeconds) {
    this.targetId = targetId;
    this.attackerId = attackerId;
    this.survivalSeconds = survivalSeconds;
  }

  public UUID targetId() {
    return targetId;
  }

  public Optional<UUID> attackerId() {
    return Optional.ofNullable(attackerId);
  }

  public int survivalSeconds() {
    return survivalSeconds;
  }

  public double accumulatedDamageRatio() {
    return accumulatedDamageRatio;
  }

  void applyDamageRatio(double damageRatio) {
    accumulatedDamageRatio = Math.min(1.0, accumulatedDamageRatio + damageRatio);
  }

  public double healthRatioCeiling() {
    return Math.max(0.0, 1.0 - accumulatedDamageRatio);
  }

  boolean isDepleted() {
    return accumulatedDamageRatio >= 1.0;
  }
}
