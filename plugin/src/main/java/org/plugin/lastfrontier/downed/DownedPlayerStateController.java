package org.plugin.lastfrontier.downed;

import java.util.UUID;
import java.util.logging.Level;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

/** Applies and removes the movement and visual state of a downed player. */
final class DownedPlayerStateController {

  static final UUID MOVEMENT_MODIFIER_ID =
      UUID.fromString("e1588884-c84e-4a8f-bc9a-44e373a024fb");
  static final String MOVEMENT_MODIFIER_NAME = "lastfrontier.downed.movement";

  private final JavaPlugin plugin;
  private final DownedPoseController poseController;
  private final AttributeModifier movementModifier;

  DownedPlayerStateController(
      JavaPlugin plugin, DownedSettings settings, DownedPoseController poseController) {
    this.plugin = plugin;
    this.poseController = poseController;
    this.movementModifier =
        new AttributeModifier(
            MOVEMENT_MODIFIER_ID,
            MOVEMENT_MODIFIER_NAME,
            settings.movementSpeedMultiplier() - 1.0,
            AttributeModifier.Operation.MULTIPLY_SCALAR_1);
  }

  void apply(Player player) {
    player.setSprinting(false);
    applyMovementModifier(player);
    player.setSwimming(true);
    poseController.apply(player);
  }

  void refresh(Player player) {
    player.setSprinting(false);
    applyMovementModifier(player);
    player.setSwimming(true);
    poseController.refresh(player);
  }

  void restore(Player player) {
    try {
      removeMovementModifier(player);
      player.setSwimming(false);
      player.setSprinting(false);
      poseController.clear(player);
    } catch (RuntimeException exception) {
      plugin
          .getLogger()
          .log(Level.WARNING, "Failed to restore downed state for " + player.getName(), exception);
    }
  }

  void shutdown() {
    poseController.shutdown();
  }

  String poseImplementationName() {
    return poseController.implementationName();
  }

  private void applyMovementModifier(Player player) {
    AttributeInstance movementSpeed = player.getAttribute(Attribute.GENERIC_MOVEMENT_SPEED);
    if (movementSpeed == null) {
      return;
    }
    boolean current =
        movementSpeed.getModifiers().stream()
            .filter(modifier -> MOVEMENT_MODIFIER_ID.equals(modifier.getUniqueId()))
            .anyMatch(
                modifier ->
                    Double.compare(modifier.getAmount(), movementModifier.getAmount()) == 0
                        && modifier.getOperation() == movementModifier.getOperation());
    if (current) {
      return;
    }
    removeMovementModifier(movementSpeed);
    movementSpeed.addModifier(movementModifier);
  }

  private void removeMovementModifier(Player player) {
    AttributeInstance movementSpeed = player.getAttribute(Attribute.GENERIC_MOVEMENT_SPEED);
    if (movementSpeed != null) {
      removeMovementModifier(movementSpeed);
    }
  }

  private void removeMovementModifier(AttributeInstance movementSpeed) {
    movementSpeed.getModifiers().stream()
        .filter(modifier -> MOVEMENT_MODIFIER_ID.equals(modifier.getUniqueId()))
        .forEach(movementSpeed::removeModifier);
  }
}
