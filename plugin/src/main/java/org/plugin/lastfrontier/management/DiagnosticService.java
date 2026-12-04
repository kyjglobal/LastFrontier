package org.plugin.lastfrontier.management;

import java.util.List;
import java.util.Objects;
import org.bukkit.Bukkit;
import org.plugin.lastfrontier.border.BorderCoordinator;
import org.plugin.lastfrontier.compass.CompassCoordinator;
import org.plugin.lastfrontier.combat.CombatCoordinator;
import org.plugin.lastfrontier.downed.DownedCoordinator;
import org.plugin.lastfrontier.game.GameManager;
import org.plugin.lastfrontier.match.MatchCoordinator;
import org.plugin.lastfrontier.participant.ParticipantRegistry;
import org.plugin.lastfrontier.resource.SupplyCoordinator;
import org.plugin.lastfrontier.team.TeamCoordinator;
import org.plugin.lastfrontier.ui.UiCoordinator;
import org.plugin.lastfrontier.world.MatchWorldCoordinator;

/** Produces a compact administrator-only snapshot of every active game subsystem. */
public final class DiagnosticService {

  private final GameManager gameManager;
  private final ManagementSettings settings;
  private final GameStartValidator startValidator;
  private final ParticipantRegistry participants;
  private final TeamCoordinator teams;
  private final BorderCoordinator border;
  private final MatchCoordinator match;
  private final CombatCoordinator combat;
  private final DownedCoordinator downed;
  private final UiCoordinator ui;
  private final SupplyCoordinator supply;
  private final CompassCoordinator compass;
  private final RecoveryCoordinator recovery;
  private final MatchWorldCoordinator worlds;

  public DiagnosticService(
      GameManager gameManager,
      ManagementSettings settings,
      GameStartValidator startValidator,
      ParticipantRegistry participants,
      TeamCoordinator teams,
      BorderCoordinator border,
      MatchCoordinator match,
      CombatCoordinator combat,
      DownedCoordinator downed,
      UiCoordinator ui,
      SupplyCoordinator supply,
      CompassCoordinator compass,
      RecoveryCoordinator recovery,
      MatchWorldCoordinator worlds) {
    this.gameManager = Objects.requireNonNull(gameManager, "gameManager");
    this.settings = Objects.requireNonNull(settings, "settings");
    this.startValidator = Objects.requireNonNull(startValidator, "startValidator");
    this.participants = Objects.requireNonNull(participants, "participants");
    this.teams = Objects.requireNonNull(teams, "teams");
    this.border = Objects.requireNonNull(border, "border");
    this.match = Objects.requireNonNull(match, "match");
    this.combat = Objects.requireNonNull(combat, "combat");
    this.downed = Objects.requireNonNull(downed, "downed");
    this.ui = Objects.requireNonNull(ui, "ui");
    this.supply = Objects.requireNonNull(supply, "supply");
    this.compass = Objects.requireNonNull(compass, "compass");
    this.recovery = Objects.requireNonNull(recovery, "recovery");
    this.worlds = Objects.requireNonNull(worlds, "worlds");
  }

  public List<String> snapshot() {
    boolean worldLoaded = Bukkit.getWorld(startValidator.worldName()) != null;
    return List.of(
        "state="
            + gameManager.getState()
            + ", tasks="
            + gameManager.getRegisteredTaskCount()
            + ", debug="
            + settings.debugEnabled(),
        "world="
            + startValidator.worldName()
            + ", loaded="
            + worldLoaded
            + ", online="
            + Bukkit.getOnlinePlayers().size()
            + ", allowed="
            + settings.minimumPlayers()
            + "-"
            + settings.maximumPlayers(),
        participants.statusSummary(),
        teams.rosterSummary(),
        border.statusSummary(),
        match.statusSummary(),
        combat.statusSummary(),
        downed.statusSummary(),
        ui.statusSummary(),
        supply.statusSummary(),
        compass.statusSummary(),
        worlds.statusSummary(),
        recovery.statusSummary());
  }
}
