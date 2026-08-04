package org.plugin.lastfrontier.downed;

import com.comphenix.protocol.PacketType;
import com.comphenix.protocol.ProtocolLibrary;
import com.comphenix.protocol.ProtocolManager;
import com.comphenix.protocol.events.ListenerPriority;
import com.comphenix.protocol.events.PacketAdapter;
import com.comphenix.protocol.events.PacketContainer;
import com.comphenix.protocol.events.PacketEvent;
import com.comphenix.protocol.wrappers.EnumWrappers;
import com.comphenix.protocol.wrappers.WrappedDataValue;
import com.comphenix.protocol.wrappers.WrappedDataWatcher;
import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

/** Keeps the client-side swimming flag and pose set for downed players through metadata packets. */
final class ProtocolLibDownedPoseController implements DownedPoseController {

  private static final int ENTITY_FLAGS_INDEX = 0;
  private static final int ENTITY_POSE_INDEX = 6;
  private static final byte SWIMMING_FLAG = 0x10;

  private final JavaPlugin plugin;
  private final ProtocolManager protocolManager;
  private final Set<UUID> downedPlayers = ConcurrentHashMap.newKeySet();
  private final PacketAdapter metadataListener;

  ProtocolLibDownedPoseController(JavaPlugin plugin) {
    this.plugin = plugin;
    this.protocolManager = ProtocolLibrary.getProtocolManager();
    this.metadataListener =
        new PacketAdapter(plugin, ListenerPriority.HIGHEST, PacketType.Play.Server.ENTITY_METADATA) {
          @Override
          public void onPacketSending(PacketEvent event) {
            Player target = findDownedPlayer(event.getPacket().getIntegers().read(0));
            if (target != null) {
              forceDownedMetadata(event.getPacket(), target);
            }
          }
        };
    protocolManager.addPacketListener(metadataListener);
  }

  @Override
  public void apply(Player player) {
    downedPlayers.add(player.getUniqueId());
    sendPose(player, true);
  }

  @Override
  public void refresh(Player player) {
    downedPlayers.add(player.getUniqueId());
    sendPose(player, true);
  }

  @Override
  public void clear(Player player) {
    downedPlayers.remove(player.getUniqueId());
    sendPose(player, false);
  }

  @Override
  public void shutdown() {
    protocolManager.removePacketListener(metadataListener);
    downedPlayers.clear();
  }

  @Override
  public String implementationName() {
    return "protocollib";
  }

  private Player findDownedPlayer(int entityId) {
    for (UUID playerId : downedPlayers) {
      Player player = Bukkit.getPlayer(playerId);
      if (player != null && player.isOnline() && player.getEntityId() == entityId) {
        return player;
      }
    }
    return null;
  }

  private void forceDownedMetadata(PacketContainer packet, Player target) {
    List<WrappedDataValue> values = packet.getDataValueCollectionModifier().readSafely(0);
    List<WrappedDataValue> updated = values == null ? new ArrayList<>() : new ArrayList<>(values);
    boolean flagsReplaced = false;
    boolean poseReplaced = false;
    for (int index = 0; index < updated.size(); index++) {
      WrappedDataValue value = updated.get(index);
      if (value.getIndex() == ENTITY_FLAGS_INDEX && value.getValue() instanceof Byte flags) {
        updated.set(
            index,
            new WrappedDataValue(
                ENTITY_FLAGS_INDEX, value.getSerializer(), (byte) (flags | SWIMMING_FLAG)));
        flagsReplaced = true;
      } else if (value.getIndex() == ENTITY_POSE_INDEX) {
        updated.set(index, poseDataValue(true));
        poseReplaced = true;
      }
    }
    if (!flagsReplaced) {
      updated.add(flagsDataValue(target, true));
    }
    if (!poseReplaced) {
      updated.add(poseDataValue(true));
    }
    packet.getDataValueCollectionModifier().write(0, updated);
  }

  private void sendPose(Player target, boolean swimming) {
    try {
      PacketContainer packet = protocolManager.createPacket(PacketType.Play.Server.ENTITY_METADATA);
      packet.getIntegers().write(0, target.getEntityId());
      packet
          .getDataValueCollectionModifier()
          .write(0, List.of(flagsDataValue(target, swimming), poseDataValue(swimming)));
      for (Player viewer : Bukkit.getOnlinePlayers()) {
        if (viewer.getWorld().equals(target.getWorld())
            && (viewer.equals(target) || viewer.canSee(target))) {
          protocolManager.sendServerPacket(viewer, packet);
        }
      }
    } catch (RuntimeException exception) {
      plugin
          .getLogger()
          .log(Level.WARNING, "Failed to synchronize downed pose for " + target.getName(), exception);
    }
  }

  private WrappedDataValue flagsDataValue(Player player, boolean swimming) {
    WrappedDataWatcher watcher = WrappedDataWatcher.getEntityWatcher(player);
    Byte current = watcher.getByte(ENTITY_FLAGS_INDEX);
    byte flags = current == null ? 0 : current;
    flags = swimming ? (byte) (flags | SWIMMING_FLAG) : (byte) (flags & ~SWIMMING_FLAG);
    return new WrappedDataValue(
        ENTITY_FLAGS_INDEX, WrappedDataWatcher.Registry.get((Type) Byte.class), flags);
  }

  private WrappedDataValue poseDataValue(boolean swimming) {
    EnumWrappers.EntityPose pose =
        swimming ? EnumWrappers.EntityPose.SWIMMING : EnumWrappers.EntityPose.STANDING;
    return new WrappedDataValue(
        ENTITY_POSE_INDEX,
        WrappedDataWatcher.Registry.get((Type) EnumWrappers.getEntityPoseClass()),
        pose.toNms());
  }
}
