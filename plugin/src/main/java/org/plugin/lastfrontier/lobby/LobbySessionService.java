package org.plugin.lastfrontier.lobby;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import java.util.UUID;
import org.plugin.lastfrontier.team.BalancedTeamAllocator;

/** Pure lobby roster, team-choice and ready-state rules. */
public final class LobbySessionService {

  private final Map<UUID, LobbyParticipant> participants = new LinkedHashMap<>();
  private final BalancedTeamAllocator allocator = new BalancedTeamAllocator();
  private int teamCount;
  private TeamAssignmentMode assignmentMode = TeamAssignmentMode.DIRECT;

  public LobbySessionService(int defaultTeamCount) {
    if (defaultTeamCount < 1 || defaultTeamCount > 16) {
      throw new IllegalArgumentException("defaultTeamCount must be between 1 and 16");
    }
    this.teamCount = defaultTeamCount;
  }

  public boolean join(UUID uniqueId, String playerName) {
    Objects.requireNonNull(uniqueId, "uniqueId");
    Objects.requireNonNull(playerName, "playerName");
    LobbyParticipant existing = participants.get(uniqueId);
    if (existing != null) {
      existing.playerName = playerName;
      return false;
    }
    participants.put(uniqueId, new LobbyParticipant(uniqueId, playerName));
    rosterChanged();
    return true;
  }

  public boolean leave(UUID uniqueId) {
    if (participants.remove(uniqueId) == null) {
      return false;
    }
    rosterChanged();
    return true;
  }

  public String selectTeam(UUID uniqueId, int teamId) {
    LobbyParticipant participant = participants.get(uniqueId);
    if (participant == null) {
      return "먼저 경기에 참가해 주세요.";
    }
    if (assignmentMode != TeamAssignmentMode.DIRECT) {
      return "현재 경기는 전체 랜덤 배정 방식입니다.";
    }
    if (teamId < 1 || teamId > teamCount) {
      return "선택할 수 없는 팀입니다.";
    }
    int capacity = teamCapacity(teamId);
    int currentSize = teamSize(teamId);
    if (!Integer.valueOf(teamId).equals(participant.selectedTeamId) && currentSize >= capacity) {
      return teamId + "팀은 이미 정원이 찼습니다.";
    }
    participant.selectedTeamId = teamId;
    participant.state = LobbyParticipantState.WAITING;
    return null;
  }

  public String toggleReady(UUID uniqueId) {
    LobbyParticipant participant = participants.get(uniqueId);
    if (participant == null) {
      return "먼저 경기에 참가해 주세요.";
    }
    if (participant.state == LobbyParticipantState.READY) {
      participant.state = LobbyParticipantState.WAITING;
      return null;
    }
    if (assignmentMode == TeamAssignmentMode.DIRECT && participant.selectedTeamId == null) {
      return "팀을 선택한 뒤 준비해 주세요.";
    }
    participant.state = LobbyParticipantState.READY;
    return null;
  }

  public boolean setTeamCount(int teamCount) {
    if (teamCount < 1 || teamCount > 16) {
      return false;
    }
    if (this.teamCount == teamCount) {
      return false;
    }
    this.teamCount = teamCount;
    for (LobbyParticipant participant : participants.values()) {
      if (participant.selectedTeamId != null && participant.selectedTeamId > teamCount) {
        participant.selectedTeamId = null;
      }
    }
    normalizeTeamCapacity();
    resetReady();
    return true;
  }

  public boolean setAssignmentMode(TeamAssignmentMode assignmentMode) {
    Objects.requireNonNull(assignmentMode, "assignmentMode");
    if (this.assignmentMode == assignmentMode) {
      return false;
    }
    this.assignmentMode = assignmentMode;
    for (LobbyParticipant participant : participants.values()) {
      participant.selectedTeamId = null;
    }
    resetReady();
    return true;
  }

  public LobbyStartCheck validate(boolean requireReady) {
    int participantCount = participants.size();
    if (participantCount == 0) {
      return LobbyStartCheck.deny("참가자가 없습니다.");
    }
    if (teamCount > participantCount) {
      return LobbyStartCheck.deny(
          "참가자 " + participantCount + "명보다 팀 수 " + teamCount + "개가 많습니다.");
    }
    if (assignmentMode == TeamAssignmentMode.DIRECT) {
      for (LobbyParticipant participant : participants.values()) {
        if (participant.selectedTeamId == null) {
          return LobbyStartCheck.deny(participant.playerName + " 님이 팀을 선택하지 않았습니다.");
        }
      }
      for (int teamId = 1; teamId <= teamCount; teamId++) {
        if (teamSize(teamId) != teamCapacity(teamId)) {
          return LobbyStartCheck.deny("팀 인원이 균등하게 구성되지 않았습니다.");
        }
      }
    }
    if (requireReady) {
      for (LobbyParticipant participant : participants.values()) {
        if (participant.state != LobbyParticipantState.READY) {
          return LobbyStartCheck.deny("아직 준비하지 않은 참가자가 있습니다.");
        }
      }
    }
    return LobbyStartCheck.allow();
  }

  public MatchPlan buildPlan(Random random) {
    LobbyStartCheck check = validate(false);
    if (!check.allowed()) {
      throw new IllegalStateException(check.reason());
    }
    List<LobbyParticipant> ordered = new ArrayList<>(participants.values());
    ordered.sort(Comparator.comparing(LobbyParticipant::uniqueId));
    List<MatchEntrant> entrants =
        ordered.stream()
            .map(participant -> new MatchEntrant(participant.uniqueId, participant.playerName))
            .toList();
    Map<UUID, Integer> assignments = new LinkedHashMap<>();
    if (assignmentMode == TeamAssignmentMode.RANDOM) {
      Map<Integer, List<LobbyParticipant>> allocated = allocator.allocate(ordered, teamCount, random);
      for (Map.Entry<Integer, List<LobbyParticipant>> entry : allocated.entrySet()) {
        for (LobbyParticipant participant : entry.getValue()) {
          assignments.put(participant.uniqueId, entry.getKey());
        }
      }
    } else {
      for (LobbyParticipant participant : ordered) {
        assignments.put(participant.uniqueId, participant.selectedTeamId);
      }
    }
    return new MatchPlan(entrants, teamCount, assignmentMode, assignments);
  }

  public void resetReady() {
    for (LobbyParticipant participant : participants.values()) {
      participant.state = LobbyParticipantState.WAITING;
    }
  }

  public boolean isParticipating(UUID uniqueId) {
    return participants.containsKey(uniqueId);
  }

  public LobbyParticipantView participant(UUID uniqueId) {
    LobbyParticipant participant = participants.get(uniqueId);
    return participant == null ? null : participant.view();
  }

  public List<LobbyParticipantView> participants() {
    return participants.values().stream().map(LobbyParticipant::view).toList();
  }

  public int participantCount() {
    return participants.size();
  }

  public int readyCount() {
    return (int)
        participants.values().stream()
            .filter(participant -> participant.state == LobbyParticipantState.READY)
            .count();
  }

  public int teamCount() {
    return teamCount;
  }

  public TeamAssignmentMode assignmentMode() {
    return assignmentMode;
  }

  public int teamSize(int teamId) {
    return (int)
        participants.values().stream()
            .filter(participant -> Integer.valueOf(teamId).equals(participant.selectedTeamId))
            .count();
  }

  public int teamCapacity(int teamId) {
    if (teamId < 1 || teamId > teamCount) {
      return 0;
    }
    int base = participants.size() / teamCount;
    int remainder = participants.size() % teamCount;
    return base + (teamId <= remainder ? 1 : 0);
  }

  private void rosterChanged() {
    normalizeTeamCapacity();
    resetReady();
  }

  private void normalizeTeamCapacity() {
    for (int teamId = 1; teamId <= teamCount; teamId++) {
      int capacity = teamCapacity(teamId);
      int retained = 0;
      for (LobbyParticipant participant : participants.values()) {
        if (!Integer.valueOf(teamId).equals(participant.selectedTeamId)) {
          continue;
        }
        retained++;
        if (retained > capacity) {
          participant.selectedTeamId = null;
          participant.state = LobbyParticipantState.WAITING;
        }
      }
    }
  }

  private static final class LobbyParticipant {
    private final UUID uniqueId;
    private String playerName;
    private LobbyParticipantState state = LobbyParticipantState.WAITING;
    private Integer selectedTeamId;

    private LobbyParticipant(UUID uniqueId, String playerName) {
      this.uniqueId = uniqueId;
      this.playerName = playerName;
    }

    private UUID uniqueId() {
      return uniqueId;
    }

    private LobbyParticipantView view() {
      return new LobbyParticipantView(uniqueId, playerName, state, selectedTeamId);
    }
  }
}
