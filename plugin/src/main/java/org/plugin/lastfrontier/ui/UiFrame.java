package org.plugin.lastfrontier.ui;

import java.util.List;

/** Fully composed text and progress values for one UI refresh. */
public record UiFrame(
    String actionBar,
    String bossTitle,
    double bossProgress,
    UiBossTone bossTone,
    List<String> sidebarLines) {

  public UiFrame {
    sidebarLines = List.copyOf(sidebarLines);
    bossProgress = Math.max(0.0, Math.min(1.0, bossProgress));
  }
}
