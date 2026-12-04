package org.plugin.lastfrontier.downed;

/** Pure distance rules that remain active even when movement was caused by received damage. */
final class RevivePositionPolicy {

  private RevivePositionPolicy() {}

  static boolean withinTargetRange(double distanceSquared, double rangeBlocks) {
    return distanceSquared <= rangeBlocks * rangeBlocks;
  }

  static boolean withinOriginMovement(
      double originX,
      double originY,
      double originZ,
      double currentX,
      double currentY,
      double currentZ,
      double maximumMovementSquared) {
    double dx = currentX - originX;
    double dy = currentY - originY;
    double dz = currentZ - originZ;
    return dx * dx + dy * dy + dz * dz <= maximumMovementSquared;
  }
}
