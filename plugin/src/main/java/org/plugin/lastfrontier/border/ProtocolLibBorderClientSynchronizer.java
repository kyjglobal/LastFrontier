package org.plugin.lastfrontier.border;

import com.comphenix.protocol.PacketType;
import com.comphenix.protocol.ProtocolLibrary;
import com.comphenix.protocol.ProtocolManager;
import com.comphenix.protocol.events.PacketContainer;
import java.util.Objects;
import org.bukkit.entity.Player;

/** Sends Minecraft's complete initialize-border packet through ProtocolLib. */
final class ProtocolLibBorderClientSynchronizer implements BorderClientSynchronizer {

  private final ProtocolManager protocolManager;

  ProtocolLibBorderClientSynchronizer() {
    protocolManager = Objects.requireNonNull(ProtocolLibrary.getProtocolManager(), "protocolManager");
  }

  @Override
  public void synchronize(Player player, BorderClientState state) {
    PacketContainer packet =
        protocolManager.createPacket(PacketType.Play.Server.INITIALIZE_BORDER, true);
    requirePacketShape(packet);
    packet
        .getDoubles()
        .write(0, state.centerX())
        .write(1, state.centerZ())
        .write(2, state.currentSize())
        .write(3, state.targetSize());
    packet.getLongs().write(0, state.transitionMillis());
    packet
        .getIntegers()
        .write(0, state.absoluteMaximumSize())
        .write(1, state.warningDistance())
        .write(2, state.warningTimeSeconds());
    protocolManager.sendServerPacket(player, packet);
  }

  @Override
  public String implementationName() {
    return "protocollib";
  }

  private void requirePacketShape(PacketContainer packet) {
    if (packet.getDoubles().size() < 4
        || packet.getLongs().size() < 1
        || packet.getIntegers().size() < 3) {
      throw new IllegalStateException(
          "ProtocolLib exposed an incompatible initialize-border packet layout");
    }
  }
}
