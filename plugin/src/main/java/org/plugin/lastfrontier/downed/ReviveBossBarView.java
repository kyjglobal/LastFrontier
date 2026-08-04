package org.plugin.lastfrontier.downed;

import java.util.Objects;

/** Pure display state for the temporary revive progress boss bar. */
public record ReviveBossBarView(String title, double progress, boolean completing) {

  public ReviveBossBarView {
    Objects.requireNonNull(title, "title");
    if (!Double.isFinite(progress) || progress < 0.0 || progress > 1.0) {
      throw new IllegalArgumentException("progress must be between 0 and 1");
    }
  }
}
