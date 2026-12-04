package org.plugin.lastfrontier.resource;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

/** Validated mapping from broken blocks to replacement item drops. */
public record LootSettings(Map<Material, BlockDropRule> blockDrops) {

  public LootSettings {
    blockDrops = Map.copyOf(new LinkedHashMap<>(blockDrops));
  }

  public static LootSettings from(YamlConfiguration configuration) {
    ConfigurationSection section = configuration.getConfigurationSection("block-drops");
    if (section == null) {
      throw new IllegalArgumentException("loot.yml must contain 'block-drops'");
    }
    Map<Material, BlockDropRule> drops = new LinkedHashMap<>();
    for (String blockName : section.getKeys(false)) {
      Material block = Material.matchMaterial(blockName);
      if (block == null || !block.isBlock()) {
        throw new IllegalArgumentException("unknown block material in loot.yml: " + blockName);
      }
      ConfigurationSection rule = section.getConfigurationSection(blockName);
      if (rule == null) {
        throw new IllegalArgumentException("loot rule must be a section: " + blockName);
      }
      Object rawResult = rule.get("material");
      Material result =
          rawResult instanceof String materialName ? Material.matchMaterial(materialName) : null;
      if (result == null) {
        throw new IllegalArgumentException("unknown result material for " + blockName);
      }
      drops.put(
          block,
          new BlockDropRule(
              result,
              new AmountRange(requiredInteger(rule, "min"), requiredInteger(rule, "max"))));
    }
    return new LootSettings(drops);
  }

  public Optional<BlockDropRule> find(Material block) {
    return Optional.ofNullable(blockDrops.get(block));
  }

  private static int requiredInteger(ConfigurationSection section, String path) {
    Object value = section.get(path);
    if (!(value instanceof Number number)
        || !Double.isFinite(number.doubleValue())
        || number.doubleValue() != Math.rint(number.doubleValue())) {
      throw new IllegalArgumentException("loot value '" + path + "' must be an integer");
    }
    return number.intValue();
  }
}
