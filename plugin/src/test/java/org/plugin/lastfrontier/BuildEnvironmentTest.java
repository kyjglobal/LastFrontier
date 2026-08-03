package org.plugin.lastfrontier;

import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class BuildEnvironmentTest {

  @Test
  void testsRunOnJava17OrNewer() {
    assertTrue(Runtime.version().feature() >= 17);
  }
}
