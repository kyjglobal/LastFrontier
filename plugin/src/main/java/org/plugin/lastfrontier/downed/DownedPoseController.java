package org.plugin.lastfrontier.downed;

import org.bukkit.entity.Player;

/** Controls the visual pose used for a downed player. */
public interface DownedPoseController {

  void apply(Player player);

  void refresh(Player player);

  void clear(Player player);

  void shutdown();

  String implementationName();
}
