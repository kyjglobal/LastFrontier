package org.plugin.lastfrontier.downed;

import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.EntityRegainHealthEvent;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.event.player.PlayerAnimationEvent;
import org.bukkit.event.player.PlayerArmorStandManipulateEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerFishEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerShearEntityEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.event.player.PlayerToggleSprintEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.projectiles.ProjectileSource;
import org.plugin.lastfrontier.combat.CombatCoordinator;
import org.plugin.lastfrontier.combat.ManagedEnvironmentalDamageEvent;
import org.plugin.lastfrontier.game.GameManager;
import org.plugin.lastfrontier.game.GameState;

/** Handles revive interaction and prevents downed participants from normal actions. */
public final class DownedListener implements Listener {

  private static final double JUMP_VERTICAL_DELTA = 0.35;

  private final GameManager gameManager;
  private final DownedCoordinator downedCoordinator;
  private final CombatCoordinator combatCoordinator;

  public DownedListener(
      GameManager gameManager,
      DownedCoordinator downedCoordinator,
      CombatCoordinator combatCoordinator) {
    this.gameManager = gameManager;
    this.downedCoordinator = downedCoordinator;
    this.combatCoordinator = combatCoordinator;
  }

  @EventHandler(priority = EventPriority.MONITOR)
  public void onJoin(PlayerJoinEvent event) {
    if (gameManager.getState().isActive()) {
      downedCoordinator.handleJoin(event.getPlayer());
    }
  }

  @EventHandler(priority = EventPriority.MONITOR)
  public void onQuit(PlayerQuitEvent event) {
    downedCoordinator.handleQuit(event.getPlayer());
  }

  @EventHandler(priority = EventPriority.HIGHEST)
  public void onReviveInteract(PlayerInteractEntityEvent event) {
    if (downedCoordinator.isDowned(event.getPlayer().getUniqueId())) {
      event.setCancelled(true);
      return;
    }
    if (gameManager.getState() != GameState.RUNNING
        || event.getHand() != EquipmentSlot.HAND
        || !(event.getRightClicked() instanceof Player target)
        || !downedCoordinator.isDowned(target.getUniqueId())) {
      return;
    }
    event.setCancelled(true);
    downedCoordinator.startRevive(event.getPlayer(), target);
  }

  @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
  public void onAttack(EntityDamageEvent event) {
    if (gameManager.getState() != GameState.RUNNING) {
      return;
    }
    combatCoordinator
        .resolvePlayerAttacker(event)
        .filter(player -> downedCoordinator.isDowned(player.getUniqueId()))
        .ifPresent(ignored -> event.setCancelled(true));
  }

  @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
  public void onDamageCancelsRevive(EntityDamageEvent event) {
    boolean borderDamage =
        event instanceof ManagedEnvironmentalDamageEvent managed
            && managed.source() == ManagedEnvironmentalDamageEvent.Source.BORDER;
    if (event.getEntity() instanceof Player player
        && ReviveDamagePolicy.cancelsRevive(event.getFinalDamage(), borderDamage)) {
      downedCoordinator.cancelReviveFor(player.getUniqueId());
    }
  }

  @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
  public void onRegainHealth(EntityRegainHealthEvent event) {
    if (event.getEntity() instanceof Player player
        && downedCoordinator.isDowned(player.getUniqueId())) {
      event.setCancelled(true);
    }
  }

  @EventHandler(priority = EventPriority.HIGHEST)
  public void onMove(PlayerMoveEvent event) {
    Player player = event.getPlayer();
    Location to = event.getTo();
    if (to == null || !downedCoordinator.isDowned(player.getUniqueId())) {
      return;
    }
    player.setSprinting(false);
    Location from = event.getFrom();
    if (!from.getWorld().equals(to.getWorld())) {
      return;
    }
    double verticalDelta = to.getY() - from.getY();
    if (verticalDelta > JUMP_VERTICAL_DELTA && player.getVelocity().getY() > 0.2) {
      Location grounded = to.clone();
      grounded.setY(from.getY());
      event.setTo(grounded);
    }
  }

  @EventHandler(priority = EventPriority.HIGHEST)
  public void onToggleSprint(PlayerToggleSprintEvent event) {
    if (downedCoordinator.isDowned(event.getPlayer().getUniqueId())) {
      event.setCancelled(true);
      event.getPlayer().setSprinting(false);
    }
  }

  @EventHandler(priority = EventPriority.HIGHEST)
  public void onInteract(PlayerInteractEvent event) {
    if (downedCoordinator.isDowned(event.getPlayer().getUniqueId())) {
      event.setCancelled(true);
    }
  }

  @EventHandler(priority = EventPriority.HIGHEST)
  public void onAnimation(PlayerAnimationEvent event) {
    if (downedCoordinator.isDowned(event.getPlayer().getUniqueId())) {
      event.setCancelled(true);
    }
  }

  @EventHandler(priority = EventPriority.HIGHEST)
  public void onHeldItemChange(PlayerItemHeldEvent event) {
    if (downedCoordinator.isDowned(event.getPlayer().getUniqueId())) {
      event.setCancelled(true);
    }
  }

  @EventHandler(priority = EventPriority.HIGHEST)
  public void onArmorStandManipulate(PlayerArmorStandManipulateEvent event) {
    if (downedCoordinator.isDowned(event.getPlayer().getUniqueId())) {
      event.setCancelled(true);
    }
  }

  @EventHandler(priority = EventPriority.HIGHEST)
  public void onFish(PlayerFishEvent event) {
    if (downedCoordinator.isDowned(event.getPlayer().getUniqueId())) {
      event.setCancelled(true);
    }
  }

  @EventHandler(priority = EventPriority.HIGHEST)
  public void onShear(PlayerShearEntityEvent event) {
    if (downedCoordinator.isDowned(event.getPlayer().getUniqueId())) {
      event.setCancelled(true);
    }
  }

  @EventHandler(priority = EventPriority.HIGHEST)
  public void onShootBow(EntityShootBowEvent event) {
    if (event.getEntity() instanceof Player player
        && downedCoordinator.isDowned(player.getUniqueId())) {
      event.setCancelled(true);
    }
  }

  @EventHandler(priority = EventPriority.HIGHEST)
  public void onProjectileLaunch(ProjectileLaunchEvent event) {
    ProjectileSource source = event.getEntity().getShooter();
    if (source instanceof Player player
        && downedCoordinator.isDowned(player.getUniqueId())) {
      event.setCancelled(true);
    }
  }

  @EventHandler(priority = EventPriority.HIGHEST)
  public void onBreak(BlockBreakEvent event) {
    if (downedCoordinator.isDowned(event.getPlayer().getUniqueId())) {
      event.setCancelled(true);
    }
  }

  @EventHandler(priority = EventPriority.HIGHEST)
  public void onPlace(BlockPlaceEvent event) {
    if (downedCoordinator.isDowned(event.getPlayer().getUniqueId())) {
      event.setCancelled(true);
    }
  }

  @EventHandler(priority = EventPriority.HIGHEST)
  public void onDrop(PlayerDropItemEvent event) {
    if (downedCoordinator.isDowned(event.getPlayer().getUniqueId())) {
      event.setCancelled(true);
    }
  }

  @EventHandler(priority = EventPriority.HIGHEST)
  public void onPickup(EntityPickupItemEvent event) {
    if (event.getEntity() instanceof Player player
        && downedCoordinator.isDowned(player.getUniqueId())) {
      event.setCancelled(true);
    }
  }

  @EventHandler(priority = EventPriority.HIGHEST)
  public void onConsume(PlayerItemConsumeEvent event) {
    if (downedCoordinator.isDowned(event.getPlayer().getUniqueId())) {
      event.setCancelled(true);
    }
  }

  @EventHandler(priority = EventPriority.HIGHEST)
  public void onSwapHands(PlayerSwapHandItemsEvent event) {
    if (downedCoordinator.isDowned(event.getPlayer().getUniqueId())) {
      event.setCancelled(true);
    }
  }

  @EventHandler(priority = EventPriority.HIGHEST)
  public void onInventoryOpen(InventoryOpenEvent event) {
    if (event.getPlayer() instanceof Player player
        && downedCoordinator.isDowned(player.getUniqueId())) {
      event.setCancelled(true);
    }
  }

  @EventHandler(priority = EventPriority.HIGHEST)
  public void onInventoryClick(InventoryClickEvent event) {
    if (event.getWhoClicked() instanceof Player player
        && downedCoordinator.isDowned(player.getUniqueId())) {
      event.setCancelled(true);
    }
  }

  @EventHandler(priority = EventPriority.HIGHEST)
  public void onInventoryDrag(InventoryDragEvent event) {
    if (event.getWhoClicked() instanceof Player player
        && downedCoordinator.isDowned(player.getUniqueId())) {
      event.setCancelled(true);
    }
  }
}
