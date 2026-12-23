package com.einsteinmods.festiveseasons.client.model;

import com.einsteinmods.festiveseasons.FestiveSeasons;
import com.einsteinmods.festiveseasons.core.SnowEdge;
import com.einsteinmods.festiveseasons.core.TinselColour;
import com.einsteinmods.festiveseasons.core.TreeDecorations;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import net.fabricmc.fabric.api.client.renderer.v1.sprite.SpriteFinder;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ModelDebugName;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.data.AtlasIds;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

/**
 * The mod's block-atlas sprites, baked once per model bake ({@link ModelBaker#compute}) and shared
 * by every wrapped block state.
 */
record FestiveSprites(
    Material.Baked snowTop,
    Material.Baked snowSide,
    List<Material.Baked> lightLayouts,
    Material.Baked doorWreath,
    Material.Baked leafWreath,
    Material.Baked frostEdge,
    List<Material.Baked> garlandLayouts,
    List<Material.Baked> tinselLayouts,
    List<Material.Baked> fenceCobwebLayouts,
    List<Material.Baked> leafCobwebLayouts,
    List<Material.Baked> paperGarlandLayouts,
    Material.Baked groundSnowSide,
    SpriteFinder blockSprites,
    Map<TextureAtlasSprite, Optional<SnowCopies>> snowCopies) {

  private static final ModelDebugName DEBUG_NAME = () -> FestiveSeasons.MOD_ID + " festive sprites";

  /** Shared-operation key: {@code compute} runs once per bake for this key. */
  static final ModelBaker.SharedOperationKey<FestiveSprites> KEY = FestiveSprites::bake;

  private static FestiveSprites bake(ModelBaker baker) {
    return new FestiveSprites(
        sprite(baker, "snow_cap_top"),
        sprite(baker, "snow_cap_side"),
        layouts(baker, "lights_"),
        sprite(baker, "door_wreath"),
        sprite(baker, "leaf_wreath"),
        sprite(baker, "frost_edge"),
        layouts(baker, "garland_"),
        tinsel(baker),
        List.of(sprite(baker, "fence_cobweb_1"), sprite(baker, "fence_cobweb_2")),
        List.of(sprite(baker, "leaf_cobweb_1"), sprite(baker, "leaf_cobweb_2")),
        List.of(sprite(baker, "paper_garland_1"), sprite(baker, "paper_garland_2")),
        vanillaSprite(baker, "grass_block_snow"),
        baker.materials().spriteFinder(AtlasIds.BLOCKS),
        new ConcurrentHashMap<>());
  }

  /**
   * The snowy copies ({@link SnowySpriteSource}) of the block sprite {@code sprite}, or null when
   * it has none (one of the mod's own sprites, or a texture outside {@code block/}). Looked up once
   * per sprite and remembered; later calls allocate nothing.
   */
  @Nullable SnowCopies snowCopies(TextureAtlasSprite sprite) {
    Optional<SnowCopies> copies = snowCopies.get(sprite);
    if (copies == null) {
      copies = findSnowCopies(sprite);
      snowCopies.put(sprite, copies);
    }
    return copies.orElse(null);
  }

  private static Optional<SnowCopies> findSnowCopies(TextureAtlasSprite sprite) {
    Identifier name = sprite.contents().name();
    if (!SnowySpriteSource.isBlockTexture(name)) {
      return Optional.empty();
    }
    Material.@Nullable Baked snow = stitched(SnowySpriteSource.snowId(name));
    if (snow == null) {
      return Optional.empty();
    }
    return Optional.of(
        new SnowCopies(
            snow,
            stitched(SnowySpriteSource.edgeId(name, SnowEdge.Side.TOP)),
            stitched(SnowySpriteSource.edgeId(name, SnowEdge.Side.LEFT)),
            stitched(SnowySpriteSource.edgeId(name, SnowEdge.Side.BOTTOM)),
            stitched(SnowySpriteSource.edgeId(name, SnowEdge.Side.RIGHT)),
            SnowySpriteSource.isOverlay(name)));
  }

  /** The block-atlas sprite {@code id}, or null when the atlas does not hold it. */
  private static Material.@Nullable Baked stitched(Identifier id) {
    TextureAtlasSprite sprite =
        Minecraft.getInstance().getAtlasManager().getAtlasOrThrow(AtlasIds.BLOCKS).getSprite(id);
    return sprite.contents().name().equals(id) ? new Material.Baked(sprite, false) : null;
  }

  private static Material.Baked vanillaSprite(ModelBaker baker, String name) {
    return baker
        .materials()
        .get(new Material(Identifier.withDefaultNamespace("block/" + name)), DEBUG_NAME);
  }

  /** Sprite of fence cobweb layout {@code layout} ({@code FenceCobwebs#layout}, from 1). */
  Material.Baked fenceCobweb(int layout) {
    return fenceCobwebLayouts.get(layout - 1);
  }

  /** Sprite of light layout {@code layout} ({@code TreeDecorations#lightLayout}, from 1). */
  Material.Baked lights(int layout) {
    return lightLayouts.get(layout - 1);
  }

  /** Spooky trees' corner web, layout {@code layout} ({@code FenceCobwebs#layout}, from 1). */
  Material.Baked leafCobweb(int layout) {
    return leafCobwebLayouts.get(layout - 1);
  }

  /** Halloween's paper garland, layout {@code layout} ({@code PaperGarlands#layout}, from 1). */
  Material.Baked paperGarland(int layout) {
    return paperGarlandLayouts.get(layout - 1);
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

  /**
   * A block sprite's copies: the sprite mixed towards snow by today's cover ({@link
   * SnowySpriteSource}), the whole sprite with the snowy edge along its top (and, for blocks that
   * can lie down, along its other sides); {@code overlay} is true for a side overlay (the grass
   * side's).
   */
  record SnowCopies(
      Material.Baked snow,
      Material.@Nullable Baked edgeTop,
      Material.@Nullable Baked edgeLeft,
      Material.@Nullable Baked edgeBottom,
      Material.@Nullable Baked edgeRight,
      boolean overlay) {

    /** The copy with the snowy edge along {@code side}, or null when there is none. */
    Material.@Nullable Baked edge(SnowEdge.Side side) {
      return switch (side) {
        case TOP -> edgeTop;
        case LEFT -> edgeLeft;
        case BOTTOM -> edgeBottom;
        case RIGHT -> edgeRight;
      };
    }
  }
}
