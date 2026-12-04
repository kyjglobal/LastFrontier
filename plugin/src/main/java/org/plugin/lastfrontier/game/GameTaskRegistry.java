package org.plugin.lastfrontier.game;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/** Tracks cancellable game work so one cleanup call can release every scheduled task. */
public final class GameTaskRegistry {

  private final Set<CancellableTask> tasks =
      Collections.newSetFromMap(new IdentityHashMap<>());

  public synchronized <T extends CancellableTask> T register(T task) {
    T requiredTask = Objects.requireNonNull(task, "task");
    tasks.add(requiredTask);
    return requiredTask;
  }

  public synchronized boolean unregister(CancellableTask task) {
    return tasks.remove(task);
  }

  public synchronized int size() {
    return tasks.size();
  }

  public int cancelAll() {
    List<CancellableTask> pendingTasks;
    synchronized (this) {
      pendingTasks = new ArrayList<>(tasks);
      tasks.clear();
    }

    RuntimeException failure = null;
    for (CancellableTask task : pendingTasks) {
      try {
        task.cancel();
      } catch (RuntimeException exception) {
        if (failure == null) {
          failure = exception;
        } else {
          failure.addSuppressed(exception);
        }
      }
    }

    if (failure != null) {
      throw failure;
    }
    return pendingTasks.size();
  }

  @FunctionalInterface
  public interface CancellableTask {
    void cancel();
  }
}
