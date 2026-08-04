package org.plugin.lastfrontier.ui;

import java.util.Arrays;
import java.util.List;

/** A player-facing message split into semantic color segments. */
public record UiMessage(List<UiTextSegment> segments) {

  public UiMessage {
    segments = List.copyOf(segments);
  }

  public static UiMessage of(UiTextSegment... segments) {
    return new UiMessage(Arrays.asList(segments));
  }

  public String plainText() {
    return segments.stream().map(UiTextSegment::text).collect(java.util.stream.Collectors.joining());
  }
}
