package org.plugin.lastfrontier.border;

import org.bukkit.WorldBorder;

/** Captures every Bukkit world-border value changed by LastFrontier. */
public record WorldBorderSnapshot(
    double centerX,
    double centerZ,
    double size,
    int warningDistance,
    int warningTime,
    double damageBuffer,
    double damageAmount) {

  public static WorldBorderSnapshot capture(WorldBorder border) {
    return new WorldBorderSnapshot(
        border.getCenter().getX(),
        border.getCenter().getZ(),
        border.getSize(),
        border.getWarningDistance(),
        border.getWarningTime(),
        border.getDamageBuffer(),
        border.getDamageAmount());
  }

  public void restore(WorldBorder border) {
    border.setCenter(centerX, centerZ);
    border.setSize(size);
    border.setWarningDistance(warningDistance);
    border.setWarningTime(warningTime);
    border.setDamageBuffer(damageBuffer);
    border.setDamageAmount(damageAmount);
  }
}
