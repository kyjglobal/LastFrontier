package org.plugin.lastfrontier.combat;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Random;
import java.util.UUID;
import java.util.logging.Level;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.plugin.lastfrontier.participant.Participant;
import org.plugin.lastfrontier.participant.ParticipantRegistry;
import org.plugin.lastfrontier.participant.ParticipantState;
import org.plugin.lastfrontier.statistics.CombatStatisticsService;

/** Applies participant health, damage balancing and kill rewards. */
public final class CombatCoordinator {

  private final JavaPlugin plugin;
  private final CombatSettings settings;
  private final ParticipantRegistry participants;
  private final CombatRules rules;
  private final CombatAttackerResolver attackerResolver = new CombatAttackerResolver();
  private final Random random;
  private final CombatStatisticsService statistics;
  private final Map<UUID, Double> originalMaximumHealthBases = new HashMap<>();
  private int reducedDamageEvents;
  private int rewardedKills;
  private boolean prepared;

  public CombatCoordinator(
      JavaPlugin plugin,
      CombatSettings settings,
      ParticipantRegistry participants,
      Random random) {
    this(plugin, settings, participants, random, new CombatStatisticsService());
  }

  public CombatCoordinator(
      JavaPlugin plugin,
      CombatSettings settings,
      ParticipantRegistry participants,
      Random random,
      CombatStatisticsService statistics) {
    this.plugin = Objects.requireNonNull(plugin, "plugin");
    this.settings = Objects.requireNonNull(settings, "settings");
    this.participants = Objects.requireNonNull(participants, "participants");
    this.rules = new CombatRules(settings);
    this.random = Objects.requireNonNull(random, "random");
    this.statistics = Objects.requireNonNull(statistics, "statistics");
  }

  public void prepareGame() {
    if (prepared) {
      throw new IllegalStateException("Combat runtime is already prepared");
    }
    prepared = true;
    statistics.prepare(participants.all());
    for (Participant participant : participants.all()) {
      if (participant.getState() != ParticipantState.ALIVE || !participant.isConnected()) {
        continue;
      }
      Player player = Bukkit.getPlayer(participant.getUniqueId());
      if (player != null && player.isOnline()) {
        applyDoubledHealth(player);
      }
    }
  }

  public void handleJoin(Player player) {
    if (!prepared || !isActiveParticipant(player)) {
      return;
    }
    Double originalBase = originalMaximumHealthBases.get(player.getUniqueId());
    if (originalBase != null) {
      applyMaximumHealth(player, originalBase);
    }
  }

  public void reduceNonPlayerDamage(EntityDamageEvent event) {
    if (!prepared
        || event instanceof ManagedEnvironmentalDamageEvent
        || !(event.getEntity() instanceof Player player)
        || !isActiveParticipant(player)
        || attackerResolver.resolvePlayer(event).isPresent()) {
      return;
    }
    event.setDamage(rules.adjustedDamage(event.getDamage(), false));
    reducedDamageEvents++;
  }

  public Optional<Player> resolvePlayerAttacker(EntityDamageEvent event) {
    return attackerResolver.resolvePlayer(event);
  }

  public boolean recordParticipantDamage(EntityDamageEvent event) {
    if (!prepared || event.isCancelled() || !(event.getEntity() instanceof Player target)) {
      return false;
    }
    Player attacker = attackerResolver.resolvePlayer(event).orElse(null);
    if (attacker == null || attacker.getUniqueId().equals(target.getUniqueId())) {
      return false;
    }
    double remainingHealth = target.getHealth() + target.getAbsorptionAmount();
    double actualDamage = Math.min(Math.max(0.0, event.getFinalDamage()), remainingHealth);
    return statistics.recordDamage(
        attacker.getUniqueId(), target.getUniqueId(), actualDamage);
  }

  public boolean rewardKill(Player killer) {
    if (!prepared || !isActiveParticipant(killer)) {
      return false;
    }
    CombatReward reward = rules.rollReward(random);
    giveOrDrop(killer, new ItemStack(Material.GUNPOWDER, reward.gunpowder()));
    if (reward.amethystShards() > 0) {
      giveOrDrop(killer, new ItemStack(Material.AMETHYST_SHARD, reward.amethystShards()));
    }
    rewardedKills++;
    return true;
  }

  public void resetGame() {
    for (Map.Entry<UUID, Double> entry : new HashMap<>(originalMaximumHealthBases).entrySet()) {
      Player player = Bukkit.getPlayer(entry.getKey());
      if (player == null || !player.isOnline()) {
        continue;
      }
      try {
        restoreMaximumHealth(player, entry.getValue());
      } catch (RuntimeException exception) {
        plugin
            .getLogger()
            .log(
                Level.WARNING,
                "Failed to restore maximum health for " + player.getName() + '.',
                exception);
      }
    }
    originalMaximumHealthBases.clear();
    reducedDamageEvents = 0;
    rewardedKills = 0;
    statistics.resetActive();
    prepared = false;
  }

  public String statusSummary() {
    return "combat="
        + (prepared ? "active" : "inactive")
        + ", non-player-damage="
        + settings.nonPlayerDamageMultiplier()
        + "x, max-health="
        + settings.maximumHealthMultiplier()
        + "x"
        + ", health="
        + originalMaximumHealthBases.size()
        + ", reduced-damage="
        + reducedDamageEvents
        + ", rewarded-kills="
        + rewardedKills;
  }

  private void applyDoubledHealth(Player player) {
    AttributeInstance attribute = maximumHealthAttribute(player);
    double originalBase = attribute.getBaseValue();
    originalMaximumHealthBases.putIfAbsent(player.getUniqueId(), originalBase);
    applyMaximumHealth(player, originalBase);
  }

  private void applyMaximumHealth(Player player, double originalBase) {
    AttributeInstance attribute = maximumHealthAttribute(player);
    attribute.setBaseValue(originalBase * settings.maximumHealthMultiplier());
    player.setHealth(attribute.getValue());
  }

  private void restoreMaximumHealth(Player player, double originalBase) {
    AttributeInstance attribute = maximumHealthAttribute(player);
    attribute.setBaseValue(originalBase);
    if (player.getHealth() > attribute.getValue()) {
      player.setHealth(attribute.getValue());
    }
  }

  private AttributeInstance maximumHealthAttribute(Player player) {
    AttributeInstance attribute = player.getAttribute(Attribute.GENERIC_MAX_HEALTH);
    if (attribute == null) {
      throw new IllegalStateException("Maximum health attribute is unavailable for " + player.getName());
    }
    return attribute;
  }

  private boolean isActiveParticipant(Player player) {
    ParticipantState state =
        participants
            .find(player.getUniqueId())
            .map(Participant::getState)
            .orElse(null);
    return state == ParticipantState.ALIVE || state == ParticipantState.DOWNED;
  }

  private void giveOrDrop(Player player, ItemStack item) {
    for (ItemStack overflow : player.getInventory().addItem(item).values()) {
      player.getWorld().dropItemNaturally(player.getLocation(), overflow);
    }
  }
}
