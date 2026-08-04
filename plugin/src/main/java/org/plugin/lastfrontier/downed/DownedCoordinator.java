package org.plugin.lastfrontier.downed;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Level;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.boss.BossBar;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;
import org.plugin.lastfrontier.combat.CombatCoordinator;
import org.plugin.lastfrontier.game.GameTaskRegistry;
import org.plugin.lastfrontier.match.EliminationBatchResult;
import org.plugin.lastfrontier.match.MatchCoordinator;
import org.plugin.lastfrontier.participant.Participant;
import org.plugin.lastfrontier.participant.ParticipantRegistry;
import org.plugin.lastfrontier.participant.ParticipantState;
import org.plugin.lastfrontier.ui.ActionBarOverrideProvider;
import org.plugin.lastfrontier.ui.UiMessage;

/** Connects downed timers and revive progress to Bukkit players and match elimination. */
public final class DownedCoordinator implements ActionBarOverrideProvider {

  private static final double MAX_REVIVER_MOVEMENT_SQUARED = 0.25 * 0.25;
  private static final int DAMAGE_MOVEMENT_GRACE_TICKS = 10;

  private final JavaPlugin plugin;
  private final DownedSettings settings;
  private final ParticipantRegistry participants;
  private final MatchCoordinator matchCoordinator;
  private final CombatCoordinator combatCoordinator;
  private final GameTaskRegistry taskRegistry;
  private final DownedService service;
  private final DownedPlayerStateController playerStateController;
  private final TaCZDownedActionController taczActionController;
  private final DownedUiComposer uiComposer = new DownedUiComposer();
  private final Map<UUID, BossBar> reviveBossBars = new LinkedHashMap<>();
  private final Set<UUID> unavailableReviveBossBars = new HashSet<>();
  private DownedTicker ticker;
  private boolean prepared;

  public DownedCoordinator(
      JavaPlugin plugin,
      DownedSettings settings,
      ParticipantRegistry participants,
      MatchCoordinator matchCoordinator,
      CombatCoordinator combatCoordinator,
      GameTaskRegistry taskRegistry,
      DownedPoseController poseController) {
    this.plugin = Objects.requireNonNull(plugin, "plugin");
    this.settings = Objects.requireNonNull(settings, "settings");
    this.participants = Objects.requireNonNull(participants, "participants");
    this.matchCoordinator = Objects.requireNonNull(matchCoordinator, "matchCoordinator");
    this.combatCoordinator = Objects.requireNonNull(combatCoordinator, "combatCoordinator");
    this.taskRegistry = Objects.requireNonNull(taskRegistry, "taskRegistry");
    this.service = new DownedService(settings);
    this.playerStateController =
        new DownedPlayerStateController(
            plugin, settings, Objects.requireNonNull(poseController, "poseController"));
    this.taczActionController =
        TaCZDownedActionController.create(plugin, service::isDowned);
  }

  public void prepareGame() {
    if (prepared) {
      throw new IllegalStateException("Downed runtime is already prepared");
    }
    clearAllReviveBossBars();
    service.clear();
    prepared = true;
  }

  public void startGame() {
    if (!prepared || ticker != null) {
      return;
    }
    DownedTicker newTicker = new DownedTicker();
    ticker = newTicker;
    taskRegistry.register(newTicker);
    try {
      newTicker.schedule();
    } catch (RuntimeException exception) {
      newTicker.cancel();
      throw exception;
    }
  }

  public void resetGame() {
    if (ticker != null) {
      ticker.cancel();
    }
    clearAllReviveBossBars();
    for (Participant participant : participants.all()) {
      Player player = Bukkit.getPlayer(participant.getUniqueId());
      if (player != null && player.isOnline()) {
        restorePlayerState(player);
      }
    }
    service.clear();
    ticker = null;
    prepared = false;
  }

  public boolean isDowned(UUID playerId) {
    return prepared && service.isDowned(playerId);
  }

  public void shutdown() {
    taczActionController.shutdown();
    playerStateController.shutdown();
  }

  public boolean handleLethalDamage(Player target, Optional<Player> attacker) {
    Participant participant = participants.find(target.getUniqueId()).orElse(null);
    if (!prepared || participant == null || matchCoordinator.getOutcome().isTerminal()) {
      return false;
    }
    if (participant.getState() == ParticipantState.ALIVE) {
      return putDown(target, attacker.map(Player::getUniqueId).orElse(null), true);
    }
    if (participant.getState() == ParticipantState.DOWNED) {
      UUID rewardId =
          attacker
              .filter(player -> !player.getUniqueId().equals(target.getUniqueId()))
              .map(Player::getUniqueId)
              .or(() -> service.record(target.getUniqueId()).flatMap(DownedRecord::attackerId))
              .orElse(null);
      finalizeEliminations(singleReward(target.getUniqueId(), rewardId), List.of(target.getUniqueId()));
      return true;
    }
    return false;
  }

  /** Applies the same state transition when a mod bypasses the normal lethal-damage interception. */
  public boolean handleUnexpectedDeath(Player target, Player killer) {
    Participant participant = participants.find(target.getUniqueId()).orElse(null);
    if (!prepared || participant == null || matchCoordinator.getOutcome().isTerminal()) {
      return false;
    }
    UUID attackerId =
        killer == null || killer.getUniqueId().equals(target.getUniqueId())
            ? null
            : killer.getUniqueId();
    if (participant.getState() == ParticipantState.ALIVE) {
      return putDown(target, attackerId, false);
    }
    if (participant.getState() == ParticipantState.DOWNED) {
      UUID rewardId =
          attackerId != null
              ? attackerId
              : service.record(target.getUniqueId()).flatMap(DownedRecord::attackerId).orElse(null);
      finalizeEliminations(singleReward(target.getUniqueId(), rewardId), List.of(target.getUniqueId()));
      return true;
    }
    return false;
  }

  public void handleRespawn(Player player) {
    ParticipantState state =
        participants.find(player.getUniqueId()).map(Participant::getState).orElse(null);
    if (state == ParticipantState.DOWNED) {
      applyDownedPlayerState(player, true);
    } else if (state == ParticipantState.ELIMINATED) {
      matchCoordinator.applyEliminatedPlayerState(player);
    }
  }

  public void handleJoin(Player player) {
    if (isDowned(player.getUniqueId())) {
      applyDownedPlayerState(player, false);
    }
  }

  public void handleQuit(Player player) {
    cancelReviveFor(player.getUniqueId());
    if (isDowned(player.getUniqueId())) {
      restorePlayerState(player);
    }
  }

  public boolean startRevive(Player reviver, Player target) {
    if (!prepared || !reviver.isSneaking() || !canRevive(reviver, target)) {
      return false;
    }
    Location origin = reviver.getLocation();
    boolean started =
        service.startRevive(
            reviver.getUniqueId(),
            target.getUniqueId(),
            origin.getWorld().getUID(),
            origin.getX(),
            origin.getY(),
            origin.getZ());
    if (started) {
      syncReviveBossBar(target.getUniqueId());
      reviver.sendMessage(
          ChatColor.RED
              + "( LastFrontier ) "
              + ChatColor.WHITE
              + target.getName()
              + "님을 구조하기 시작했습니다.");
    }
    return started;
  }

  public void cancelReviveFor(UUID playerId) {
    Optional<ReviveSession> session = service.reviveForPlayer(playerId);
    if (service.cancelReviveFor(playerId)) {
      session.ifPresent(value -> clearReviveBossBar(value.targetId()));
    }
  }

  public void preserveReviveAfterDamage(UUID playerId) {
    service.allowReviveDamageMovement(playerId, DAMAGE_MOVEMENT_GRACE_TICKS);
  }

  @Override
  public Optional<UiMessage> actionBar(UUID playerId) {
    if (!prepared) {
      return Optional.empty();
    }
    if (service.reviveForPlayer(playerId).isPresent()) {
      return Optional.empty();
    }
    if (!service.isDowned(playerId)) {
      return Optional.empty();
    }
    Player player = Bukkit.getPlayer(playerId);
    double healthRatio = service.healthRatioCeiling(playerId);
    if (player != null && player.isOnline() && !player.isDead()) {
      AttributeInstance maximumHealth = player.getAttribute(Attribute.GENERIC_MAX_HEALTH);
      double maximum = maximumHealth == null ? 20.0 : maximumHealth.getValue();
      healthRatio = maximum <= 0.0 ? 0.0 : player.getHealth() / maximum;
    }
    return Optional.of(uiComposer.downed((int) Math.round(healthRatio * 100.0)));
  }

  public String statusSummary() {
    return "downed="
        + (prepared ? "active" : "inactive")
        + ", players="
        + service.records().size()
        + ", revives="
        + service.reviveSessions().size()
        + ", survival="
        + settings.survivalSeconds()
        + "->"
        + settings.minimumSurvivalSeconds()
        + "s(-"
        + settings.survivalStackPenaltySeconds()
        + "/stack)"
        + ", revive="
        + settings.reviveDurationSeconds()
        + "s, movement="
        + Math.round(settings.movementSpeedMultiplier() * 100.0)
        + "%, pose="
        + playerStateController.poseImplementationName()
        + ", actions="
        + taczActionController.implementationName();
  }

  private boolean putDown(Player target, UUID attackerId, boolean applyPlayerState) {
    Participant participant = participants.find(target.getUniqueId()).orElse(null);
    if (participant == null
        || participant.getState() != ParticipantState.ALIVE
        || participant.getTeamId() == null) {
      return false;
    }
    if (!DownedTeamPolicy.hasOtherStandingTeammate(participants.all(), participant)) {
      eliminateTeamWithoutDowning(participant.getTeamId(), target.getUniqueId(), attackerId);
      return true;
    }
    if (!service.putDown(target.getUniqueId(), attackerId)) {
      return false;
    }
    participant.setState(ParticipantState.DOWNED);
    if (applyPlayerState && !target.isDead()) {
      applyDownedPlayerState(target, true);
    }
    target.sendTitle(
        ChatColor.DARK_RED + "기절했습니다!",
        ChatColor.WHITE + "팀원의 구조를 기다리세요",
        0,
        40,
        10);
    Player attacker = attackerId == null ? null : Bukkit.getPlayer(attackerId);
    if (attacker != null && attacker.isOnline()) {
      attacker.sendMessage(
          ChatColor.RED
              + "( LastFrontier ) "
              + ChatColor.WHITE
              + target.getName()
              + "님을 기절시켰습니다!");
    }

    return true;
  }

  private void eliminateTeamWithoutDowning(int teamId, UUID lethalTargetId, UUID attackerId) {
    List<UUID> targetIds = DownedTeamPolicy.activeTeamMembers(participants.all(), teamId);
    Map<UUID, UUID> rewardIds = rewardIds(targetIds);
    rewardIds.put(lethalTargetId, attackerId);
    finalizeEliminations(rewardIds, targetIds);
  }

  private void finalizeEliminations(Map<UUID, UUID> rewardIds, List<UUID> targetIds) {
    for (UUID targetId : targetIds) {
      clearReviveBossBar(targetId);
      service.removeDowned(targetId);
      Player target = Bukkit.getPlayer(targetId);
      if (target != null && target.isOnline()) {
        restorePlayerState(target);
      }
    }
    EliminationBatchResult result = matchCoordinator.eliminateAll(targetIds);
    for (UUID eliminatedId : result.eliminatedIds()) {
      UUID rewardId = rewardIds.get(eliminatedId);
      Player rewardPlayer = rewardId == null ? null : Bukkit.getPlayer(rewardId);
      if (rewardPlayer != null && rewardPlayer.isOnline()) {
        combatCoordinator.rewardKill(rewardPlayer);
      }
    }
  }

  private Map<UUID, UUID> rewardIds(List<UUID> targetIds) {
    Map<UUID, UUID> rewardIds = new LinkedHashMap<>();
    for (UUID targetId : targetIds) {
      rewardIds.put(
          targetId, service.record(targetId).flatMap(DownedRecord::attackerId).orElse(null));
    }
    return rewardIds;
  }

  private Map<UUID, UUID> singleReward(UUID targetId, UUID rewardId) {
    Map<UUID, UUID> rewards = new LinkedHashMap<>();
    rewards.put(targetId, rewardId);
    return rewards;
  }

  private void tick() {
    for (ReviveSession session : new ArrayList<>(service.reviveSessions())) {
      if (!isReviveValid(session)) {
        cancelReviveFor(session.targetId());
      }
    }
    Map<UUID, UUID> rewardIds =
        rewardIds(service.records().stream().map(DownedRecord::targetId).toList());
    DownedTickResult result = service.advance();
    syncDownedDamage();
    if (!result.depleted().isEmpty()) {
      finalizeEliminations(rewardIds, result.depleted());
    }
    for (ReviveCompletion completion : result.revived()) {
      completeRevive(completion);
    }
    syncReviveBossBars();
    for (DownedRecord record : service.records()) {
      Player player = Bukkit.getPlayer(record.targetId());
      if (player != null && player.isOnline() && !player.isDead()) {
        taczActionController.refresh(player);
        playerStateController.refresh(player);
      }
    }
  }

  private void syncDownedDamage() {
    for (DownedRecord record : service.records()) {
      Player player = Bukkit.getPlayer(record.targetId());
      if (player == null || !player.isOnline() || player.isDead()) {
        continue;
      }
      AttributeInstance maximumHealth = player.getAttribute(Attribute.GENERIC_MAX_HEALTH);
      double maximum = maximumHealth == null ? 20.0 : maximumHealth.getValue();
      double damageHealthCeiling = maximum * service.healthRatioCeiling(record.targetId());
      if (damageHealthCeiling > 0.0 && player.getHealth() > damageHealthCeiling) {
        player.setHealth(damageHealthCeiling);
      }
    }
  }

  private boolean isReviveValid(ReviveSession session) {
    Player reviver = Bukkit.getPlayer(session.reviverId());
    Player target = Bukkit.getPlayer(session.targetId());
    if (reviver == null
        || target == null
        || !reviver.isOnline()
        || !target.isOnline()
        || !reviver.isSneaking()
        || !canReviveIgnoringDistance(reviver, target)) {
      return false;
    }
    Location current = reviver.getLocation();
    if (!current.getWorld().getUID().equals(session.originWorldId())) {
      return false;
    }
    if (session.hasDamageMovementGrace()) {
      session.reanchorAfterDamage(
          current.getX(), current.getY(), current.getZ(), settings.updateTicks());
      return true;
    }
    if (reviver.getLocation().distanceSquared(target.getLocation())
        > settings.reviveRangeBlocks() * settings.reviveRangeBlocks()) {
      return false;
    }
    double dx = current.getX() - session.originX();
    double dy = current.getY() - session.originY();
    double dz = current.getZ() - session.originZ();
    return dx * dx + dy * dy + dz * dz <= MAX_REVIVER_MOVEMENT_SQUARED;
  }

  private boolean canRevive(Player reviver, Player target) {
    if (!canReviveIgnoringDistance(reviver, target)) {
      return false;
    }
    return reviver.getLocation().distanceSquared(target.getLocation())
        <= settings.reviveRangeBlocks() * settings.reviveRangeBlocks();
  }

  private boolean canReviveIgnoringDistance(Player reviver, Player target) {
    Participant reviverParticipant = participants.find(reviver.getUniqueId()).orElse(null);
    Participant targetParticipant = participants.find(target.getUniqueId()).orElse(null);
    if (reviverParticipant == null
        || targetParticipant == null
        || reviverParticipant.getState() != ParticipantState.ALIVE
        || targetParticipant.getState() != ParticipantState.DOWNED
        || reviverParticipant.getTeamId() == null
        || !reviverParticipant.getTeamId().equals(targetParticipant.getTeamId())
        || !reviver.getWorld().equals(target.getWorld())) {
      return false;
    }
    return true;
  }

  private void completeRevive(ReviveCompletion completion) {
    clearReviveBossBar(completion.targetId());
    Participant participant = participants.find(completion.targetId()).orElse(null);
    if (participant == null || participant.getState() != ParticipantState.DOWNED) {
      return;
    }
    participant.setState(ParticipantState.ALIVE);
    Player target = Bukkit.getPlayer(completion.targetId());
    if (target != null && target.isOnline() && !target.isDead()) {
      restorePlayerState(target);
      AttributeInstance maximumHealth = target.getAttribute(Attribute.GENERIC_MAX_HEALTH);
      double maximum = maximumHealth == null ? 20.0 : maximumHealth.getValue();
      target.setHealth(Math.max(1.0, maximum * settings.reviveHealthRatio()));
      target.sendTitle(
          ChatColor.GREEN + "구조되었습니다!", ChatColor.WHITE + "전투에 복귀했습니다", 0, 30, 10);
    }
    Player reviver = Bukkit.getPlayer(completion.reviverId());
    if (reviver != null && reviver.isOnline()) {
      reviver.sendMessage(
          ChatColor.RED
              + "( LastFrontier ) "
              + ChatColor.WHITE
              + (target == null ? completion.targetId() : target.getName())
              + "님을 구조했습니다!");
    }
  }

  private void applyDownedPlayerState(Player player, boolean resetHealth) {
    player.closeInventory();
    if (resetHealth) {
      player.setAbsorptionAmount(0.0);
      AttributeInstance maximumHealth = player.getAttribute(Attribute.GENERIC_MAX_HEALTH);
      double maximum = maximumHealth == null ? 20.0 : maximumHealth.getValue();
      player.setHealth(maximum);
    }
    taczActionController.apply(player);
    playerStateController.apply(player);
  }

  private void restorePlayerState(Player player) {
    playerStateController.restore(player);
  }

  private void syncReviveBossBars() {
    List<UUID> activeTargets =
        service.reviveSessions().stream().map(ReviveSession::targetId).toList();
    for (UUID targetId : new ArrayList<>(reviveBossBars.keySet())) {
      if (!activeTargets.contains(targetId)) {
        clearReviveBossBar(targetId);
      }
    }
    for (UUID targetId : activeTargets) {
      syncReviveBossBar(targetId);
    }
  }

  private void syncReviveBossBar(UUID targetId) {
    ReviveSession session = service.reviveForTarget(targetId).orElse(null);
    if (session == null) {
      clearReviveBossBar(targetId);
      return;
    }
    if (unavailableReviveBossBars.contains(targetId)) {
      return;
    }
    try {
      ReviveBossBarView view =
          uiComposer.reviveBossBar(
              service.reviveRemainingTicks(targetId), service.reviveProgress(targetId));
      BossBar bossBar = reviveBossBars.get(targetId);
      if (bossBar == null) {
        bossBar = Bukkit.createBossBar("", BarColor.YELLOW, BarStyle.SOLID);
        reviveBossBars.put(targetId, bossBar);
      }
      bossBar.setTitle(
          (view.completing() ? ChatColor.GREEN : ChatColor.YELLOW) + view.title());
      bossBar.setColor(view.completing() ? BarColor.GREEN : BarColor.YELLOW);
      bossBar.setProgress(view.progress());
      bossBar.setVisible(true);
      addBossBarViewer(bossBar, session.reviverId());
      addBossBarViewer(bossBar, session.targetId());
    } catch (RuntimeException exception) {
      clearReviveBossBar(targetId);
      unavailableReviveBossBars.add(targetId);
      plugin
          .getLogger()
          .log(
              Level.WARNING,
              "Revive boss bar is unavailable for target " + targetId + ".",
              exception);
    }
  }

  private void addBossBarViewer(BossBar bossBar, UUID playerId) {
    Player player = Bukkit.getPlayer(playerId);
    if (player != null && player.isOnline() && !bossBar.getPlayers().contains(player)) {
      bossBar.addPlayer(player);
    }
  }

  private void clearReviveBossBar(UUID targetId) {
    unavailableReviveBossBars.remove(targetId);
    BossBar bossBar = reviveBossBars.remove(targetId);
    if (bossBar != null) {
      try {
        bossBar.setVisible(false);
        bossBar.removeAll();
      } catch (RuntimeException exception) {
        plugin
            .getLogger()
            .log(Level.WARNING, "Failed to clear revive boss bar for " + targetId + ".", exception);
      }
    }
  }

  private void clearAllReviveBossBars() {
    for (UUID targetId : new ArrayList<>(reviveBossBars.keySet())) {
      clearReviveBossBar(targetId);
    }
    reviveBossBars.clear();
    unavailableReviveBossBars.clear();
  }

  private final class DownedTicker implements Runnable, GameTaskRegistry.CancellableTask {

    private BukkitTask task;
    private boolean cancelled;

    void schedule() {
      task =
          Bukkit.getScheduler()
              .runTaskTimer(plugin, this, settings.updateTicks(), settings.updateTicks());
    }

    @Override
    public void run() {
      try {
        tick();
      } catch (RuntimeException exception) {
        plugin
            .getLogger()
            .log(Level.SEVERE, "Downed runtime tick failed without stopping the match.", exception);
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
      if (ticker == this) {
        ticker = null;
      }
    }
  }
}
