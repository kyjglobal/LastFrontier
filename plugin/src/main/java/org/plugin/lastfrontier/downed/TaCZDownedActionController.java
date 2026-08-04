package org.plugin.lastfrontier.downed;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.logging.Level;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

/** Optionally blocks TaCZ actions at the Forge event bus without a hard mod dependency. */
final class TaCZDownedActionController {

  private static final List<EventBinding> EVENT_BINDINGS =
      List.of(
          new EventBinding("com.tacz.guns.api.event.common.GunShootEvent", "getShooter"),
          new EventBinding("com.tacz.guns.api.event.common.GunFireEvent", "getShooter"),
          new EventBinding("com.tacz.guns.api.event.common.GunReloadEvent", "getEntity"),
          new EventBinding("com.tacz.guns.api.event.common.GunMeleeEvent", "getShooter"),
          new EventBinding("com.tacz.guns.api.event.common.GunFireSelectEvent", "getShooter"));

  private final JavaPlugin plugin;
  private final Predicate<UUID> isDowned;
  private final List<Consumer<Object>> forgeListeners = new ArrayList<>();
  private Object eventBus;
  private Method unregisterMethod;
  private Method operatorFromLivingEntity;
  private Method operatorAim;
  private Method operatorCancelReload;
  private boolean active;
  private boolean runtimeWarningLogged;

  private TaCZDownedActionController(JavaPlugin plugin, Predicate<UUID> isDowned) {
    this.plugin = plugin;
    this.isDowned = isDowned;
  }

  static TaCZDownedActionController create(JavaPlugin plugin, Predicate<UUID> isDowned) {
    TaCZDownedActionController controller =
        new TaCZDownedActionController(plugin, isDowned);
    controller.initialize();
    return controller;
  }

  void apply(Player player) {
    if (active) {
      invokeOperator(player, true);
    }
  }

  void refresh(Player player) {
    if (active) {
      invokeOperator(player, false);
    }
  }

  void shutdown() {
    if (eventBus != null && unregisterMethod != null) {
      for (Consumer<Object> listener : new ArrayList<>(forgeListeners)) {
        try {
          unregisterMethod.invoke(eventBus, listener);
        } catch (IllegalAccessException | InvocationTargetException exception) {
          plugin
              .getLogger()
              .log(Level.WARNING, "Failed to unregister a TaCZ downed-action listener.", exception);
        }
      }
    }
    forgeListeners.clear();
    active = false;
  }

  String implementationName() {
    return active ? "tacz-forge-events" : "bukkit-only";
  }

  private void initialize() {
    try {
      Class<?> minecraftForgeClass = loadClass("net.minecraftforge.common.MinecraftForge");
      eventBus = minecraftForgeClass.getField("EVENT_BUS").get(null);
      unregisterMethod = eventBus.getClass().getMethod("unregister", Object.class);
      Method addListener = findForgeAddListener(eventBus.getClass());
      Class<?> eventPriorityClass = loadClass("net.minecraftforge.eventbus.api.EventPriority");
      Object highestPriority = enumConstant(eventPriorityClass, "HIGHEST");

      for (EventBinding binding : EVENT_BINDINGS) {
        registerEvent(addListener, highestPriority, binding);
      }

      Class<?> operatorClass = loadClass("com.tacz.guns.api.entity.IGunOperator");
      operatorFromLivingEntity = findMethod(operatorClass, "fromLivingEntity", 1);
      operatorAim = operatorClass.getMethod("aim", boolean.class);
      operatorCancelReload = operatorClass.getMethod("cancelReload");
      active = forgeListeners.size() == EVENT_BINDINGS.size();
      if (active) {
        plugin
            .getLogger()
            .info("Downed TaCZ actions are blocked through cancellable Forge gun events.");
      }
    } catch (ReflectiveOperationException | RuntimeException exception) {
      shutdown();
      plugin
          .getLogger()
          .log(
              Level.WARNING,
              "TaCZ Forge action blocking is unavailable; Bukkit downed-action blocking remains active.",
              exception);
    }
  }

  private void registerEvent(Method addListener, Object priority, EventBinding binding)
      throws ReflectiveOperationException {
    Class<?> eventClass = loadClass(binding.eventClassName());
    Method entityAccessor = eventClass.getMethod(binding.entityAccessorName());
    Method logicalSideAccessor = eventClass.getMethod("getLogicalSide");
    Method cancellationMethod = eventClass.getMethod("setCanceled", boolean.class);
    Consumer<Object> listener =
        event ->
            cancelIfDowned(event, entityAccessor, logicalSideAccessor, cancellationMethod);
    addListener.invoke(eventBus, priority, false, eventClass, listener);
    forgeListeners.add(listener);
  }

  private void cancelIfDowned(
      Object event,
      Method entityAccessor,
      Method logicalSideAccessor,
      Method cancellationMethod) {
    try {
      Object logicalSide = logicalSideAccessor.invoke(event);
      if (logicalSide == null || !"SERVER".equals(logicalSide.toString())) {
        return;
      }
      Object entity = entityAccessor.invoke(event);
      if (entity == null) {
        return;
      }
      Player player = bukkitPlayer(entity);
      if (player != null && isDowned.test(player.getUniqueId())) {
        cancellationMethod.invoke(event, true);
      }
    } catch (ReflectiveOperationException | RuntimeException exception) {
      warnOnce("Failed to cancel a TaCZ action for a downed player.", exception);
    }
  }

  private Player bukkitPlayer(Object entity) throws ReflectiveOperationException {
    try {
      Object bukkitEntity = entity.getClass().getMethod("getBukkitEntity").invoke(entity);
      return bukkitEntity instanceof Player player ? player : null;
    } catch (NoSuchMethodException exception) {
      for (Method method : entity.getClass().getMethods()) {
        if (method.getParameterCount() == 0 && method.getReturnType() == UUID.class) {
          Object uniqueId = method.invoke(entity);
          return uniqueId instanceof UUID uuid ? Bukkit.getPlayer(uuid) : null;
        }
      }
      throw exception;
    }
  }

  private void invokeOperator(Player player, boolean cancelReload) {
    try {
      Object handle = player.getClass().getMethod("getHandle").invoke(player);
      Object operator = operatorFromLivingEntity.invoke(null, handle);
      if (cancelReload) {
        operatorCancelReload.invoke(operator);
      }
      operatorAim.invoke(operator, false);
    } catch (ReflectiveOperationException | RuntimeException exception) {
      warnOnce("Failed to clear a downed player's TaCZ aiming or reload state.", exception);
    }
  }

  private void warnOnce(String message, Exception exception) {
    if (runtimeWarningLogged) {
      return;
    }
    runtimeWarningLogged = true;
    plugin.getLogger().log(Level.WARNING, message, exception);
  }

  private Class<?> loadClass(String name) throws ClassNotFoundException {
    return Class.forName(name, true, plugin.getServer().getClass().getClassLoader());
  }

  private Method findForgeAddListener(Class<?> eventBusClass) throws NoSuchMethodException {
    for (Method method : eventBusClass.getMethods()) {
      Class<?>[] parameters = method.getParameterTypes();
      if (method.getName().equals("addListener")
          && parameters.length == 4
          && parameters[1] == boolean.class
          && parameters[2] == Class.class
          && Consumer.class.isAssignableFrom(parameters[3])) {
        return method;
      }
    }
    throw new NoSuchMethodException(
        "Forge IEventBus.addListener(priority, receiveCancelled, class, consumer)");
  }

  private Method findMethod(Class<?> type, String name, int parameterCount)
      throws NoSuchMethodException {
    for (Method method : type.getMethods()) {
      if (method.getName().equals(name) && method.getParameterCount() == parameterCount) {
        return method;
      }
    }
    throw new NoSuchMethodException(type.getName() + '.' + name);
  }

  @SuppressWarnings({"rawtypes", "unchecked"})
  private Object enumConstant(Class<?> enumClass, String name) {
    return Enum.valueOf((Class<? extends Enum>) enumClass.asSubclass(Enum.class), name);
  }

  private record EventBinding(String eventClassName, String entityAccessorName) {}
}
