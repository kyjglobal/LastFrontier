package org.plugin.lastfrontier.downed;

/** Decides whether a received damage event interrupts an active revive session. */
final class ReviveDamagePolicy {

  private ReviveDamagePolicy() {}

  static boolean cancelsRevive(double finalDamage, boolean borderDamage) {
    return finalDamage > 0.0 && !borderDamage;
  }
}
