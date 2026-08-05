package org.plugin.lastfrontier.border;

import org.bukkit.entity.Player;

/** Sends the active match border to one client after a world or phase change. */
interface BorderClientSynchronizer {

  void synchronize(Player player, BorderClientState state);

  String implementationName();
}
