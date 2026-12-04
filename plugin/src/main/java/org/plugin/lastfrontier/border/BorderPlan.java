package org.plugin.lastfrontier.border;

import java.util.List;

/** Immutable complete border path for one game. */
public record BorderPlan(List<BorderStageTarget> targets) {

  public BorderPlan {
    targets = List.copyOf(targets);
    if (targets.isEmpty()) {
      throw new IllegalArgumentException("border plan must not be empty");
    }
  }
}
