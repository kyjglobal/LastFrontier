package org.plugin.lastfrontier.combat;

import java.util.Objects;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDamageEvent;

/** Plugin-owned environmental damage that must bypass the generic 50% environment reduction. */
public final class ManagedEnvironmentalDamageEvent extends EntityDamageEvent {

  public enum Source {
    BORDER,
    SUDDEN_DEATH
  }

  private final Source source;

  public ManagedEnvironmentalDamageEvent(
      Player player, DamageCause cause, double damage, Source source) {
    super(player, cause, damage);
    this.source = Objects.requireNonNull(source, "source");
  }

  public Source source() {
    return source;
  }
}
