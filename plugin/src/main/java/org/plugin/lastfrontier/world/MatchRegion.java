package org.plugin.lastfrontier.world;

/** One non-overlapping square region reserved for a single match. */
public record MatchRegion(int index, double centerX, double centerZ) {}
