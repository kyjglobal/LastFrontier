package org.plugin.lastfrontier.border;

import java.util.Objects;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.entity.Player;

/** Draws only the nearby sections of the square border for one player. */
final class BorderParticleRenderer {

  private static final double NORMAL_SPREAD = 0.02;
  private static final Color BORDER_BLUE = Color.fromRGB(40, 150, 255);
  private static final Color ACCENT_WHITE = Color.fromRGB(255, 255, 255);

  private final BorderParticleSettings settings;
  private final Particle.DustOptions primaryDust;
  private final Particle.DustOptions accentDust;

  BorderParticleRenderer(BorderParticleSettings settings) {
    this.settings = Objects.requireNonNull(settings, "settings");
    this.primaryDust = new Particle.DustOptions(BORDER_BLUE, settings.particleSize());
    this.accentDust = new Particle.DustOptions(ACCENT_WHITE, settings.accentParticleSize());
  }

  void render(Player player, BorderZone zone) {
    Objects.requireNonNull(player, "player");
    Objects.requireNonNull(zone, "zone");
    Location location = player.getLocation();
    double halfSize = zone.size() / 2.0;
    double minimumX = zone.center().x() - halfSize;
    double maximumX = zone.center().x() + halfSize;
    double minimumZ = zone.center().z() - halfSize;
    double maximumZ = zone.center().z() + halfSize;
    double particleY = wallCenterY(player.getWorld(), location.getY());

    renderXEdge(player, minimumX, minimumZ, maximumZ, location, particleY);
    renderXEdge(player, maximumX, minimumZ, maximumZ, location, particleY);
    renderZEdge(player, minimumZ, minimumX, maximumX, location, particleY);
    renderZEdge(player, maximumZ, minimumX, maximumX, location, particleY);
  }

  private void renderXEdge(
      Player player,
      double edgeX,
      double edgeMinimumZ,
      double edgeMaximumZ,
      Location viewer,
      double particleY) {
    double normalDistance = Math.abs(viewer.getX() - edgeX);
    if (normalDistance > settings.renderDistance()) {
      return;
    }
    double tangentRadius =
        Math.sqrt(
            settings.renderDistance() * settings.renderDistance()
                - normalDistance * normalDistance);
    double start = Math.max(edgeMinimumZ, viewer.getZ() - tangentRadius);
    double end = Math.min(edgeMaximumZ, viewer.getZ() + tangentRadius);
    forEachSegment(
        start,
        end,
        (center, length) ->
            spawn(player, edgeX, particleY, center, NORMAL_SPREAD, length / 6.0));
  }

  private void renderZEdge(
      Player player,
      double edgeZ,
      double edgeMinimumX,
      double edgeMaximumX,
      Location viewer,
      double particleY) {
    double normalDistance = Math.abs(viewer.getZ() - edgeZ);
    if (normalDistance > settings.renderDistance()) {
      return;
    }
    double tangentRadius =
        Math.sqrt(
            settings.renderDistance() * settings.renderDistance()
                - normalDistance * normalDistance);
    double start = Math.max(edgeMinimumX, viewer.getX() - tangentRadius);
    double end = Math.min(edgeMaximumX, viewer.getX() + tangentRadius);
    forEachSegment(
        start,
        end,
        (center, length) ->
            spawn(player, center, particleY, edgeZ, length / 6.0, NORMAL_SPREAD));
  }

  private void forEachSegment(double start, double end, SegmentConsumer consumer) {
    if (start >= end) {
      return;
    }
    for (double cursor = start; cursor < end; cursor += settings.segmentLength()) {
      double segmentEnd = Math.min(end, cursor + settings.segmentLength());
      consumer.accept((cursor + segmentEnd) / 2.0, segmentEnd - cursor);
    }
  }

  private void spawn(
      Player player,
      double x,
      double y,
      double z,
      double spreadX,
      double spreadZ) {
    spawnDust(
        player,
        x,
        y,
        z,
        settings.particlesPerSegment(),
        spreadX,
        spreadZ,
        primaryDust);
    if (settings.accentParticlesPerSegment() > 0) {
      spawnDust(
          player,
          x,
          y,
          z,
          settings.accentParticlesPerSegment(),
          spreadX,
          spreadZ,
          accentDust);
    }
  }

  private void spawnDust(
      Player player,
      double x,
      double y,
      double z,
      int count,
      double spreadX,
      double spreadZ,
      Particle.DustOptions options) {
    player.spawnParticle(
        Particle.REDSTONE,
        x,
        y,
        z,
        count,
        spreadX,
        settings.wallHeight() / 6.0,
        spreadZ,
        0.0,
        options);
  }

  private double wallCenterY(World world, double playerY) {
    double halfHeight = settings.wallHeight() / 2.0;
    double desired = playerY + settings.verticalCenterOffset();
    double minimum = world.getMinHeight() + halfHeight;
    double maximum = world.getMaxHeight() - halfHeight;
    return Math.max(minimum, Math.min(maximum, desired));
  }

  @FunctionalInterface
  private interface SegmentConsumer {
    void accept(double center, double length);
  }
}
