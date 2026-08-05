package org.plugin.lastfrontier.border;

import java.util.Objects;
import org.bukkit.WorldBorder;

/** Converts the pure border runtime into the complete packet payload. */
final class BorderClientStateFactory {

  private static final int ABSOLUTE_MAXIMUM_SIZE = 29_999_984;

  BorderClientState create(BorderRuntime runtime, BorderSettings settings) {
    Objects.requireNonNull(runtime, "runtime");
    Objects.requireNonNull(settings, "settings");
    BorderUpdate update = runtime.snapshot();
    double targetSize = update.currentSize();
    long transitionMillis = 0L;
    if (update.phase() == BorderPhase.SHRINKING) {
      targetSize =
          runtime
              .nextTarget()
              .map(target -> target.stage().size())
              .orElse(update.currentSize());
      transitionMillis = update.remainingTicks() * 50L;
    }
    return new BorderClientState(
        update.center().x(),
        update.center().z(),
        update.currentSize(),
        targetSize,
        transitionMillis,
        ABSOLUTE_MAXIMUM_SIZE,
        settings.warningDistance(),
        settings.warningTimeSeconds());
  }

  BorderClientState create(WorldBorder border) {
    Objects.requireNonNull(border, "border");
    return new BorderClientState(
        border.getCenter().getX(),
        border.getCenter().getZ(),
        border.getSize(),
        border.getSize(),
        0L,
        ABSOLUTE_MAXIMUM_SIZE,
        border.getWarningDistance(),
        border.getWarningTime());
  }
}
