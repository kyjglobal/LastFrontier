package org.plugin.lastfrontier.downed;

import java.util.List;
import java.util.UUID;

/** State changes produced by one deterministic downed-system tick. */
public record DownedTickResult(List<UUID> bledOut, List<ReviveCompletion> revived) {

  public DownedTickResult {
    bledOut = List.copyOf(bledOut);
    revived = List.copyOf(revived);
  }
}
