package org.plugin.lastfrontier.lobby;

import java.util.Objects;
import org.bukkit.ChatColor;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.plugin.lastfrontier.world.MatchWorldCoordinator;

/** Persistent lobby display and invisible hitbox that opens the command-free ready menu. */
public final class LobbyReadyStation implements Listener {

  private static final String MARKER_VALUE = "ready-station";

  private final JavaPlugin plugin;
  private final MatchWorldCoordinator worlds;
  private final LobbyMenu menu;
  private final NamespacedKey markerKey;
  private Chunk stationChunk;

  public LobbyReadyStation(
      JavaPlugin plugin, MatchWorldCoordinator worlds, LobbyMenu menu) {
    this.plugin = Objects.requireNonNull(plugin, "plugin");
    this.worlds = Objects.requireNonNull(worlds, "worlds");
    this.menu = Objects.requireNonNull(menu, "menu");
    this.markerKey = new NamespacedKey(plugin, "lobby-interaction");
  }

  public void initialize() {
    Location location = configuredLocation();
    if (location == null) {
      location = worlds.lobbySpawn().clone().add(2.5, 0.0, 0.5);
      saveLocation(location);
    }
    spawn(location);
  }

  public void moveTo(Player player) {
    if (!player.getWorld().getName().equals(worlds.lobbySpawn().getWorld().getName())) {
      player.sendMessage(ChatColor.YELLOW + "로비 월드 안에서만 준비 단말기를 이동할 수 있습니다.");
      return;
    }
    Location location = player.getLocation().clone();
    location.setX(Math.floor(location.getX()) + 0.5);
    location.setZ(Math.floor(location.getZ()) + 0.5);
    saveLocation(location);
    spawn(location);
    player.sendMessage(ChatColor.GREEN + "팀 선택 및 준비 단말기를 현재 위치로 이동했습니다.");
  }

  public void shutdown() {
    removeExisting();
    releaseStationChunk();
  }

  @EventHandler
  public void onInteract(PlayerInteractEntityEvent event) {
    if (!isStationEntity(event.getRightClicked())) {
      return;
    }
    event.setCancelled(true);
    menu.open(event.getPlayer());
  }

  @EventHandler
  public void onDamage(EntityDamageByEntityEvent event) {
    if (!isStationEntity(event.getEntity())) {
      return;
    }
    event.setCancelled(true);
    if (event.getDamager() instanceof Player player) {
      menu.open(player);
    }
  }

  private void spawn(Location base) {
    World world = base.getWorld();
    if (world == null) {
      throw new IllegalStateException("Lobby station location has no world");
    }
    removeExisting();
    releaseStationChunk();
    stationChunk = world.getChunkAt(base);
    stationChunk.load();
    stationChunk.addPluginChunkTicket(plugin);

    ItemDisplay itemDisplay =
        world.spawn(
            base.clone().add(0.0, 0.85, 0.0),
            ItemDisplay.class,
            display -> {
              mark(display);
              display.setItemStack(new ItemStack(Material.COMPASS));
              display.setBillboard(org.bukkit.entity.Display.Billboard.FIXED);
              display.setGlowing(true);
              display.setInvulnerable(true);
              display.setPersistent(false);
            });
    itemDisplay.setRotation(base.getYaw(), 0.0F);

    world.spawn(
        base.clone().add(0.0, 1.75, 0.0),
        TextDisplay.class,
        display -> {
          mark(display);
          display.setText(ChatColor.GOLD + "팀 선택 및 준비\n" + ChatColor.YELLOW + "우클릭");
          display.setBillboard(org.bukkit.entity.Display.Billboard.CENTER);
          display.setAlignment(TextDisplay.TextAlignment.CENTER);
          display.setSeeThrough(false);
          display.setShadowed(true);
          display.setInvulnerable(true);
          display.setPersistent(false);
        });

    world.spawn(
        base,
        Interaction.class,
        interaction -> {
          mark(interaction);
          interaction.setInteractionWidth(1.5F);
          interaction.setInteractionHeight(2.2F);
          interaction.setResponsive(true);
          interaction.setInvulnerable(true);
          interaction.setPersistent(false);
        });
  }

  private void mark(Entity entity) {
    entity
        .getPersistentDataContainer()
        .set(markerKey, PersistentDataType.STRING, MARKER_VALUE);
  }

  private boolean isStationEntity(Entity entity) {
    return MARKER_VALUE.equals(
        entity.getPersistentDataContainer().get(markerKey, PersistentDataType.STRING));
  }

  private void removeExisting() {
    World lobbyWorld = worlds.lobbySpawn().getWorld();
    if (lobbyWorld == null) {
      return;
    }
    for (Entity entity : lobbyWorld.getEntities()) {
      if (isStationEntity(entity)) {
        entity.remove();
      }
    }
  }

  private void releaseStationChunk() {
    if (stationChunk != null) {
      stationChunk.removePluginChunkTicket(plugin);
      stationChunk = null;
    }
  }

  private Location configuredLocation() {
    if (!plugin.getConfig().getBoolean("lobby.ready-station.configured", false)) {
      return null;
    }
    World world = worlds.lobbySpawn().getWorld();
    if (world == null) {
      throw new IllegalStateException("Lobby world is not loaded");
    }
    return new Location(
        world,
        plugin.getConfig().getDouble("lobby.ready-station.x"),
        plugin.getConfig().getDouble("lobby.ready-station.y"),
        plugin.getConfig().getDouble("lobby.ready-station.z"),
        (float) plugin.getConfig().getDouble("lobby.ready-station.yaw"),
        0.0F);
  }

  private void saveLocation(Location location) {
    plugin.getConfig().set("lobby.ready-station.configured", true);
    plugin.getConfig().set("lobby.ready-station.x", location.getX());
    plugin.getConfig().set("lobby.ready-station.y", location.getY());
    plugin.getConfig().set("lobby.ready-station.z", location.getZ());
    plugin.getConfig().set("lobby.ready-station.yaw", location.getYaw());
    plugin.saveConfig();
  }
}
