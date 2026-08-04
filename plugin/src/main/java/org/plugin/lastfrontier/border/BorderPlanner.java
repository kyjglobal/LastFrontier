package org.plugin.lastfrontier.border;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Random;

/** Generates a nested random center for every configured border stage. */
public final class BorderPlanner {

  public BorderPlan create(BorderSettings settings, Random random) {
    Objects.requireNonNull(settings, "settings");
    Objects.requireNonNull(random, "random");
    BorderPoint center =
        new BorderPoint(
            randomBetween(settings.minCenterX(), settings.maxCenterX(), random),
            randomBetween(settings.minCenterZ(), settings.maxCenterZ(), random));
    return create(settings, random, center);
  }

  public BorderPlan create(BorderSettings settings, Random random, BorderPoint initialCenter) {
    Objects.requireNonNull(settings, "settings");
    Objects.requireNonNull(random, "random");
    Objects.requireNonNull(initialCenter, "initialCenter");
    double initialHalfSize = settings.stages().get(0).size() / 2.0;
    if (Math.abs(initialCenter.x()) + initialHalfSize > 29_999_984.0
        || Math.abs(initialCenter.z()) + initialHalfSize > 29_999_984.0) {
      throw new IllegalArgumentException("initial border must stay within the Minecraft world limit");
    }

    List<BorderStageTarget> targets = new ArrayList<>();
    BorderPoint center = initialCenter;
    targets.add(new BorderStageTarget(settings.stages().get(0), center));

    for (int index = 1; index < settings.stages().size(); index++) {
      BorderStage previous = settings.stages().get(index - 1);
      BorderStage next = settings.stages().get(index);
      double maximumOffset = (previous.size() - next.size()) / 2.0;
      center =
          new BorderPoint(
              center.x() + randomBetween(-maximumOffset, maximumOffset, random),
              center.z() + randomBetween(-maximumOffset, maximumOffset, random));
      targets.add(new BorderStageTarget(next, center));
    }
    return new BorderPlan(targets);
  }

  public boolean contains(BorderStageTarget outer, BorderStageTarget inner) {
    double allowedOffset = (outer.stage().size() - inner.stage().size()) / 2.0;
    return allowedOffset >= 0.0
        && Math.abs(inner.center().x() - outer.center().x()) <= allowedOffset + 1.0e-9
        && Math.abs(inner.center().z() - outer.center().z()) <= allowedOffset + 1.0e-9;
  }

  private double randomBetween(double minimum, double maximum, Random random) {
    if (minimum == maximum) {
      return minimum;
    }
    return minimum + random.nextDouble() * (maximum - minimum);
  }
}
