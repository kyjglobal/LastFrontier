package org.plugin.lastfrontier.downed;

import java.util.UUID;

/** Pure revive progress plus the reviver's starting position for cancellation checks. */
public final class ReviveSession {

  private final UUID reviverId;
  private final UUID targetId;
  private final UUID originWorldId;
  private double originX;
  private double originY;
  private double originZ;
  private int elapsedTicks;
  private int damageMovementGraceTicks;

  ReviveSession(
      UUID reviverId,
      UUID targetId,
      UUID originWorldId,
      double originX,
      double originY,
      double originZ) {
    this.reviverId = reviverId;
    this.targetId = targetId;
    this.originWorldId = originWorldId;
    this.originX = originX;
    this.originY = originY;
    this.originZ = originZ;
  }

  public UUID reviverId() {
    return reviverId;
  }

  public UUID targetId() {
    return targetId;
  }

  public UUID originWorldId() {
    return originWorldId;
  }

  public double originX() {
    return originX;
  }

  public double originY() {
    return originY;
  }

  public double originZ() {
    return originZ;
  }

  public int elapsedTicks() {
    return elapsedTicks;
  }

  void advance(int ticks) {
    elapsedTicks += ticks;
  }

  void allowDamageMovement(int ticks) {
    damageMovementGraceTicks = Math.max(damageMovementGraceTicks, ticks);
  }

  boolean hasDamageMovementGrace() {
    return damageMovementGraceTicks > 0;
  }

  void reanchorAfterDamage(double x, double y, double z, int elapsedTicks) {
    originX = x;
    originY = y;
    originZ = z;
    damageMovementGraceTicks = Math.max(0, damageMovementGraceTicks - elapsedTicks);
  }
}
