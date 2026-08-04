package org.plugin.lastfrontier.border;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

class BorderPlannerTest {

  private final BorderPlanner planner = new BorderPlanner();

  @Test
  void sameSeedProducesTheSameCompletePlan() {
    BorderSettings settings = settings(List.of(stage(2500), stage(1000), stage(100), stage(10)));

    assertEquals(
        planner.create(settings, new Random(42L)),
        planner.create(settings, new Random(42L)));
  }

  @Test
  void everyGeneratedBorderIsFullyContainedByThePreviousStage() {
    BorderPlan plan =
        planner.create(
            settings(List.of(stage(2500), stage(2000), stage(1500), stage(500), stage(10))),
            new Random(20260804L));

    for (int index = 1; index < plan.targets().size(); index++) {
      assertTrue(planner.contains(plan.targets().get(index - 1), plan.targets().get(index)));
    }
  }

  @Test
  void exactMinimumAndMaximumOffsetsRemainValid() {
    BorderSettings settings = settings(List.of(stage(100), stage(60), stage(20)));

    BorderPlan minimumPlan = planner.create(settings, new ConstantRandom(0.0));
    BorderPlan maximumPlan = planner.create(settings, new ConstantRandom(1.0));

    for (int index = 1; index < minimumPlan.targets().size(); index++) {
      assertTrue(planner.contains(minimumPlan.targets().get(index - 1), minimumPlan.targets().get(index)));
      assertTrue(planner.contains(maximumPlan.targets().get(index - 1), maximumPlan.targets().get(index)));
    }
  }

  @Test
  void acceptsARegionCenterAsTheFirstBorderCenter() {
    BorderSettings settings = settings(List.of(stage(2500), stage(1000), stage(10)));
    BorderPoint regionCenter = new BorderPoint(4000, -4000);

    BorderPlan plan = planner.create(settings, new Random(42L), regionCenter);

    assertEquals(regionCenter, plan.targets().get(0).center());
    for (int index = 1; index < plan.targets().size(); index++) {
      assertTrue(planner.contains(plan.targets().get(index - 1), plan.targets().get(index)));
    }
  }

  private BorderSettings settings(List<BorderStage> stages) {
    return new BorderSettings(-1000, 1000, -1000, 1000, 5, 15, 20, 0.25, stages);
  }

  private BorderStage stage(double size) {
    return new BorderStage(size, 1, 1, 1);
  }

  private static final class ConstantRandom extends Random {
    private final double value;

    private ConstantRandom(double value) {
      this.value = value;
    }

    @Override
    public double nextDouble() {
      return value;
    }
  }
}
