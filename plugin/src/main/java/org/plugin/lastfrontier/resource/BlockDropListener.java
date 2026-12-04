package org.plugin.lastfrontier.resource;

import java.util.Random;
import java.util.UUID;
import java.util.logging.Level;
import org.bukkit.Location;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.entity.Item;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;
import org.plugin.lastfrontier.game.GameManager;
import org.plugin.lastfrontier.game.GameTaskRegistry;
import org.plugin.lastfrontier.participant.ParticipantRegistry;
import org.plugin.lastfrontier.participant.ParticipantState;

/** Replaces selected block drops only for living participants in a running game. */
public final class BlockDropListener implements Listener {

  private final JavaPlugin plugin;
  private final GameManager gameManager;
  private final ParticipantRegistry participants;
  private final LootSettings settings;
  private final GameTaskRegistry taskRegistry;
  private final Random random;

  public BlockDropListener(
      JavaPlugin plugin,
      GameManager gameManager,
      ParticipantRegistry participants,
      LootSettings settings,
      GameTaskRegistry taskRegistry,
      Random random) {
    this.plugin = plugin;
    this.gameManager = gameManager;
    this.participants = participants;
    this.settings = settings;
    this.taskRegistry = taskRegistry;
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
    DelayedDrop delayedDrop =
        new DelayedDrop(
            event.getPlayer().getUniqueId(),
            event.getBlock().getLocation(),
            new ItemStack(rule.material(), amount));
    taskRegistry.register(delayedDrop);
    try {
      delayedDrop.schedule();
    } catch (RuntimeException exception) {
      delayedDrop.cancel();
      throw exception;
    }
  }

  private final class DelayedDrop implements Runnable, GameTaskRegistry.CancellableTask {

    private final UUID playerId;
    private final Location location;
    private final ItemStack itemStack;
    private BukkitTask task;
    private boolean cancelled;

    private DelayedDrop(UUID playerId, Location location, ItemStack itemStack) {
      this.playerId = playerId;
      this.location = location.clone();
      this.itemStack = itemStack.clone();
    }

    private void schedule() {
      task = plugin.getServer().getScheduler().runTask(plugin, this);
    }

    @Override
    public void run() {
      taskRegistry.unregister(this);
      if (cancelled) {
        return;
      }
      ParticipantState participantState =
          participants
              .find(playerId)
              .map(participant -> participant.getState())
              .orElse(null);
      if (!ResourceEligibility.canUseCustomDrops(gameManager.getState(), participantState)) {
        return;
      }
      try {
        Item droppedItem = location.getWorld().dropItemNaturally(location, itemStack.clone());
        if (!droppedItem.isValid()) {
          plugin
              .getLogger()
              .warning(
                  "Custom resource drop was rejected: material="
                      + itemStack.getType()
                      + ", amount="
                      + itemStack.getAmount()
                      + ", location=("
                      + location.getBlockX()
                      + ","
                      + location.getBlockY()
                      + ","
                      + location.getBlockZ()
                      + ")");
        }
      } catch (RuntimeException exception) {
        plugin
            .getLogger()
            .log(Level.WARNING, "Failed to create a delayed custom resource drop.", exception);
      }
    }

    @Override
    public void cancel() {
      if (cancelled) {
        return;
      }
      cancelled = true;
      if (task != null) {
        task.cancel();
      }
      taskRegistry.unregister(this);
    }
  }
}
