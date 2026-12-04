package org.plugin.lastfrontier.downed;

import java.util.List;
import java.util.UUID;

/** State changes produced by one deterministic downed-system tick. */
public record DownedTickResult(List<UUID> depleted, List<ReviveCompletion> revived) {

  public DownedTickResult {
    depleted = List.copyOf(depleted);
    revived = List.copyOf(revived);
  }
}
