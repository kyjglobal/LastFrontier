package org.plugin.lastfrontier.downed;

import java.util.UUID;

/** A revive that completed during the latest runtime tick. */
public record ReviveCompletion(UUID reviverId, UUID targetId) {}
