package org.plugin.lastfrontier.ui;

import java.util.Objects;

/** One independently colored section of a UI message. */
public record UiTextSegment(String text, UiTextTone tone) {

  public UiTextSegment {
    text = Objects.requireNonNull(text, "text");
    tone = Objects.requireNonNull(tone, "tone");
  }
}
