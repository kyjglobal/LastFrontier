package org.plugin.lastfrontier.ui;

import java.util.List;

/** Fully composed text and progress values for one UI refresh. */
public record UiFrame(
    String actionBar,
    List<String> sidebarLines) {

  public UiFrame {
    sidebarLines = List.copyOf(sidebarLines);
  }
}
