package org.plugin.lastfrontier.downed;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/** Server-independent downed timers and revive progress for one match. */
public final class DownedService {

  private final DownedSettings settings;
  private final Map<UUID, DownedRecord> downed = new LinkedHashMap<>();
  private final Map<UUID, ReviveSession> revivesByTarget = new LinkedHashMap<>();
  private final Map<UUID, Integer> downedStacks = new LinkedHashMap<>();

  public DownedService(DownedSettings settings) {
    this.settings = Objects.requireNonNull(settings, "settings");
  }

  public boolean putDown(UUID targetId, UUID attackerId) {
    Objects.requireNonNull(targetId, "targetId");
    if (downed.containsKey(targetId)) {
      return false;
    }
    int stack = downedStacks.merge(targetId, 1, Integer::sum);
    downed.put(
        targetId, new DownedRecord(targetId, attackerId, settings.survivalSecondsForStack(stack)));
    return true;
  }

  public boolean isDowned(UUID targetId) {
    return downed.containsKey(targetId);
  }

  public Optional<DownedRecord> record(UUID targetId) {
    return Optional.ofNullable(downed.get(targetId));
  }

  public Collection<DownedRecord> records() {
    return List.copyOf(downed.values());
  }

  public Collection<ReviveSession> reviveSessions() {
    return List.copyOf(revivesByTarget.values());
  }

  public Optional<ReviveSession> reviveForTarget(UUID targetId) {
    return Optional.ofNullable(revivesByTarget.get(targetId));
  }

  public Optional<ReviveSession> reviveForPlayer(UUID playerId) {
    return revivesByTarget.values().stream()
        .filter(
            session ->
                session.targetId().equals(playerId) || session.reviverId().equals(playerId))
        .findFirst();
  }

  public boolean startRevive(
      UUID reviverId,
      UUID targetId,
      UUID originWorldId,
      double originX,
      double originY,
      double originZ) {
    Objects.requireNonNull(reviverId, "reviverId");
    Objects.requireNonNull(targetId, "targetId");
    Objects.requireNonNull(originWorldId, "originWorldId");
    if (reviverId.equals(targetId)
        || !downed.containsKey(targetId)
        || revivesByTarget.containsKey(targetId)
        || reviveForPlayer(reviverId).isPresent()) {
      return false;
    }
    revivesByTarget.put(
        targetId,
        new ReviveSession(
            reviverId, targetId, originWorldId, originX, originY, originZ));
    return true;
  }

  public boolean cancelReviveFor(UUID playerId) {
    ReviveSession direct = revivesByTarget.remove(playerId);
    if (direct != null) {
      return true;
    }
    UUID target =
        revivesByTarget.values().stream()
            .filter(session -> session.reviverId().equals(playerId))
            .map(ReviveSession::targetId)
            .findFirst()
            .orElse(null);
    return target != null && revivesByTarget.remove(target) != null;
  }

  public boolean allowReviveDamageMovement(UUID playerId, int graceTicks) {
    if (graceTicks < 1) {
      throw new IllegalArgumentException("graceTicks must be positive");
    }
    ReviveSession session = reviveForPlayer(playerId).orElse(null);
    if (session == null) {
      return false;
    }
    session.allowDamageMovement(graceTicks);
    return true;
  }

  public Optional<UUID> removeDowned(UUID targetId) {
    DownedRecord removed = downed.remove(targetId);
    cancelReviveFor(targetId);
    return removed == null ? Optional.empty() : removed.attackerId();
  }

  public double healthRatioCeiling(UUID targetId) {
    DownedRecord record = downed.get(targetId);
    if (record == null) {
      return 0.0;
    }
    return record.healthRatioCeiling();
  }

  public int downedStack(UUID targetId) {
    return downedStacks.getOrDefault(targetId, 0);
  }

  public int survivalSeconds(UUID targetId) {
    DownedRecord record = downed.get(targetId);
    return record == null ? 0 : record.survivalSeconds();
  }

  public double reviveProgress(UUID playerId) {
    return reviveForPlayer(playerId)
        .map(
            session ->
                Math.min(
                    1.0,
                    session.elapsedTicks() / (double) settings.reviveDurationTicks()))
        .orElse(0.0);
  }

  public int reviveRemainingTicks(UUID playerId) {
    return reviveForPlayer(playerId)
        .map(
            session ->
                Math.max(0, settings.reviveDurationTicks() - session.elapsedTicks()))
        .orElse(0);
  }

  public DownedTickResult advance() {
    List<UUID> depleted = new ArrayList<>();
    for (DownedRecord record : new ArrayList<>(downed.values())) {
      if (!revivesByTarget.containsKey(record.targetId())) {
        record.applyDamageRatio(settings.damageRatioPerUpdate(record.survivalSeconds()));
      }
      if (record.isDepleted()) {
        depleted.add(record.targetId());
      }
    }

    List<ReviveCompletion> revived = new ArrayList<>();
    for (ReviveSession session : new ArrayList<>(revivesByTarget.values())) {
      if (depleted.contains(session.targetId())) {
        continue;
      }
      session.advance(settings.updateTicks());
      if (session.elapsedTicks() >= settings.reviveDurationTicks()) {
        revived.add(new ReviveCompletion(session.reviverId(), session.targetId()));
      }
    }

    for (UUID targetId : depleted) {
      removeDowned(targetId);
    }
    for (ReviveCompletion completion : revived) {
      removeDowned(completion.targetId());
    }
    return new DownedTickResult(depleted, revived);
  }

  public void clear() {
    downed.clear();
    revivesByTarget.clear();
    downedStacks.clear();
  }
}
