package org.plugin.lastfrontier.ui;

import java.util.Optional;
import java.util.UUID;

/** Supplies a temporary higher-priority action bar for a player. */
@FunctionalInterface
public interface ActionBarOverrideProvider {

  ActionBarOverrideProvider NONE = ignored -> Optional.empty();

  Optional<UiMessage> actionBar(UUID playerId);
}
