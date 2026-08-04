package org.plugin.lastfrontier.ui;

import java.util.List;
import java.util.Optional;

/** Fully composed text and progress values for one UI refresh. */
public record UiFrame(
    UiMessage actionBar,
    Optional<String> centerWarning,
    List<String> sidebarLines) {

  public UiFrame {
    centerWarning = centerWarning == null ? Optional.empty() : centerWarning;
    sidebarLines = List.copyOf(sidebarLines);
  }
}
