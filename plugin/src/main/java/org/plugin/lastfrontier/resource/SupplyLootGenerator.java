package org.plugin.lastfrontier.resource;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Random;

/** Server-independent amount generation for configured supply entries. */
public final class SupplyLootGenerator {

  public List<SupplyRoll> generate(List<SupplyLootEntry> entries, Random random) {
    Objects.requireNonNull(entries, "entries");
    Objects.requireNonNull(random, "random");
    List<SupplyRoll> rolls = new ArrayList<>();
    for (SupplyLootEntry entry : entries) {
      int amount = entry.amount().roll(random);
      if (amount > 0) {
        rolls.add(new SupplyRoll(entry.slot(), entry.material(), amount));
      }
    }
    return List.copyOf(rolls);
  }
}
