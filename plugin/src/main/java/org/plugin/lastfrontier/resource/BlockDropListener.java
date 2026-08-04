package org.plugin.lastfrontier.resource;

import java.util.Random;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.inventory.ItemStack;
import org.plugin.lastfrontier.game.GameManager;
import org.plugin.lastfrontier.participant.ParticipantRegistry;
import org.plugin.lastfrontier.participant.ParticipantState;

/** Replaces selected block drops only for living participants in a running game. */
public final class BlockDropListener implements Listener {

  private final GameManager gameManager;
  private final ParticipantRegistry participants;
  private final LootSettings settings;
  private final Random random;

  public BlockDropListener(
      GameManager gameManager,
      ParticipantRegistry participants,
      LootSettings settings,
      Random random) {
    this.gameManager = gameManager;
    this.participants = participants;
    this.settings = settings;
    this.random = random;
  }

  @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
  public void onBlockBreak(BlockBreakEvent event) {
    ParticipantState participantState =
        participants
            .find(event.getPlayer().getUniqueId())
            .map(participant -> participant.getState())
            .orElse(null);
    if (!ResourceEligibility.canUseCustomDrops(gameManager.getState(), participantState)) {
      return;
    }
    BlockDropRule rule = settings.find(event.getBlock().getType()).orElse(null);
    if (rule == null) {
      return;
    }
    event.setDropItems(false);
    event.setExpToDrop(0);
    int amount = rule.amount().roll(random);
    event
        .getBlock()
        .getWorld()
        .dropItemNaturally(
            event.getBlock().getLocation(), new ItemStack(rule.material(), amount));
  }

}
