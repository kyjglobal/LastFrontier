package org.plugin.lastfrontier.world;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.plugin.lastfrontier.game.GameState;

class MatchPortalPolicyTest {

  private final MatchPortalPolicy policy = new MatchPortalPolicy("LastFrontier_match");

  @Test
  void allowsPortalsWhileNoGameIsActive() {
    assertFalse(policy.blocksCreation(GameState.IDLE, "LastFrontier_match"));
    assertFalse(policy.blocksTravel(GameState.IDLE, "LastFrontier_match", "world_nether"));
  }

  @Test
  void blocksCreationInsideTheActiveMatchWorld() {
    assertTrue(policy.blocksCreation(GameState.PREPARING, "LastFrontier_match"));
    assertTrue(policy.blocksCreation(GameState.RUNNING, "LastFrontier_match"));
    assertFalse(policy.blocksCreation(GameState.RUNNING, "LastFrontier_lobby"));
  }

  @Test
  void blocksTravelLeavingOrEnteringTheActiveMatchWorld() {
    assertTrue(policy.blocksTravel(GameState.RUNNING, "LastFrontier_match", "world_nether"));
    assertTrue(policy.blocksTravel(GameState.RUNNING, "world_the_end", "LastFrontier_match"));
    assertFalse(policy.blocksTravel(GameState.RUNNING, "world", "world_nether"));
  }
}
