package com.einsteinmods.festiveseasons.client.model;

import com.einsteinmods.festiveseasons.FestiveSeasons;
import com.einsteinmods.festiveseasons.core.TinselColour;
import com.einsteinmods.festiveseasons.core.TreeDecorations;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ModelDebugName;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;

/**
 * The mod's block-atlas sprites, baked once per model bake ({@link ModelBaker#compute}) and shared
 * by every wrapped block state.
 */
record FestiveSprites(
    Material.Baked snowTop,
    Material.Baked snowSide,
    List<Material.Baked> lightLayouts,
    Material.Baked doorWreath,
    Material.Baked frostEdge,
    List<Material.Baked> garlandLayouts,
    List<Material.Baked> tinselLayouts,
    Map<String, SnowyLeafSprites> snowyLeafSprites) {

  /**
   * Vanilla leaves with their own snowy-leaves sprites ({@code snowy_<name>} and {@code
   * snowy_<name>_side}, drawn from vanilla's leaf textures by {@code tools/make_textures.py}).
   */
  private static final List<String> SNOWY_LEAF_SPECIES =
      List.of(
          "oak_leaves",
          "spruce_leaves",
          "birch_leaves",
          "jungle_leaves",
          "acacia_leaves",
          "cherry_leaves",
          "dark_oak_leaves",
          "pale_oak_leaves",
          "mangrove_leaves",
          "red_poplar_leaves",
          "orange_poplar_leaves",
          "yellow_poplar_leaves",
          "azalea_leaves",
          "flowering_azalea_leaves");

  /** Leaves of other mods take the oak pattern. */
  private static final String FALLBACK_SPECIES = "oak_leaves";

  private static final ModelDebugName DEBUG_NAME = () -> FestiveSeasons.MOD_ID + " festive sprites";

  /** Shared-operation key: {@code compute} runs once per bake for this key. */
  static final ModelBaker.SharedOperationKey<FestiveSprites> KEY = FestiveSprites::bake;

  private static FestiveSprites bake(ModelBaker baker) {
    return new FestiveSprites(
        sprite(baker, "snow_cap_top"),
        sprite(baker, "snow_cap_side"),
        layouts(baker, "lights_"),
        sprite(baker, "door_wreath"),
        sprite(baker, "frost_edge"),
        layouts(baker, "garland_"),
        tinsel(baker),
        snowyLeaves(baker));
  }

  /** Top and side sprites of the "snowy leaves" snow style for the leaves {@code block}. */
  SnowyLeafSprites snowyLeaves(Block block) {
    Identifier id = BuiltInRegistries.BLOCK.getKey(block);
    SnowyLeafSprites own =
        id.getNamespace().equals(Identifier.DEFAULT_NAMESPACE)
            ? snowyLeafSprites.get(id.getPath())
            : null;
    return own != null ? own : snowyLeafSprites.get(FALLBACK_SPECIES);
  }

  /** Sprite of light layout {@code layout} ({@code TreeDecorations#lightLayout}, from 1). */
  Material.Baked lights(int layout) {
    return lightLayouts.get(layout - 1);
  }

  /** Sprite of garland layout {@code layout} ({@code TreeDecorations#lightLayout}, from 1). */
  Material.Baked garland(int layout) {
    return garlandLayouts.get(layout - 1);
  }

  /**
   * Sprite of tinsel in {@code colour}, sparkle layout {@code layout} ({@code
   * TreeDecorations#tinselLayout}, from 1).
   */
  Material.Baked tinsel(TinselColour colour, int layout) {
    return tinselLayouts.get(colour.ordinal() * TreeDecorations.TINSEL_LAYOUTS + layout - 1);
  }

  /** {@code tinsel_<colour>_<layout>} for every colour, in {@link #tinsel} order. */
  private static List<Material.Baked> tinsel(ModelBaker baker) {
    TinselColour[] colours = TinselColour.values();
    Material.Baked[] sprites = new Material.Baked[colours.length * TreeDecorations.TINSEL_LAYOUTS];
    for (TinselColour colour : colours) {
      String prefix = "tinsel_" + colour.name().toLowerCase(Locale.ROOT) + "_";
      for (int layout = 0; layout < TreeDecorations.TINSEL_LAYOUTS; layout++) {
        sprites[colour.ordinal() * TreeDecorations.TINSEL_LAYOUTS + layout] =
            sprite(baker, prefix + (layout + 1));
      }
    }
    return List.of(sprites);
  }

  private static Map<String, SnowyLeafSprites> snowyLeaves(ModelBaker baker) {
    Map<String, SnowyLeafSprites> sprites = new HashMap<>();
    for (String species : SNOWY_LEAF_SPECIES) {
      sprites.put(
          species,
          new SnowyLeafSprites(
              sprite(baker, "snowy_" + species), sprite(baker, "snowy_" + species + "_side")));
    }
    return Map.copyOf(sprites);
  }

  private static List<Material.Baked> layouts(ModelBaker baker, String prefix) {
    Material.Baked[] layouts = new Material.Baked[TreeDecorations.LIGHT_LAYOUTS];
    for (int index = 0; index < layouts.length; index++) {
      layouts[index] = sprite(baker, prefix + (index + 1));
    }
    return List.of(layouts);
  }

  private static Material.Baked sprite(ModelBaker baker, String name) {
    return baker.materials().get(new Material(FestiveSeasons.id("block/" + name)), DEBUG_NAME);
  }

  /** The white top and the white fringe of one kind of leaves (snow style "snowy leaves"). */
  record SnowyLeafSprites(Material.Baked top, Material.Baked side) {}
}
