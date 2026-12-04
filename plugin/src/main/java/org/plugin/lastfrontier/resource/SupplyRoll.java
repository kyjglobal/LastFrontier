package org.plugin.lastfrontier.resource;

import org.bukkit.Material;

/** One non-empty generated supply slot. */
public record SupplyRoll(int slot, Material material, int amount) {}
