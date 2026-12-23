package com.einsteinmods.festiveseasons.client.model;

import com.einsteinmods.festiveseasons.core.SnowCover;
import com.einsteinmods.festiveseasons.core.SnowEdge;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.MutableQuadView;
import net.minecraft.client.Minecraft;
import net.minecraft.client.color.block.BlockTintSource;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/**
 * Paints one of vanilla's quads with the snowy copy of its own sprite ({@link SnowySpriteSource}),
 * at the same place in it, so the snow keeps the quad's shape and holes. One pass: the copy is the
 * sprite already mixed towards snow by today's cover. A tinted quad (grass, leaves) loses its tint
 * and takes its biome colour as vertex colour instead, mixed towards white by the same cover, so
 * the green fades with the texture and both reach plain snow together.
 *
 * <p>Cost per painted quad: one sprite lookup ({@code SpriteFinder}) and one map read; a tinted
 * quad while the snow grows also one biome colour read ({@code BlockTintSource#colorInWorld}, the
 * same vanilla does for it). No allocation once the sprite's copies are known. Only while a chunk
 * section is meshed.
 */
final class SnowPaint {
  private static final int NO_TINT = -1;
  private static final int WHITE = 0xFFFFFFFF;

  /** The block being meshed on this thread, for tint colours ({@link #at}). One per thread. */
  private static final ThreadLocal<Place> PLACE = ThreadLocal.withInitial(Place::new);

  private SnowPaint() {}

  /** Remembers the block the next {@link #snow} calls on this thread paint, for its tint. */
  static void at(BlockAndTintGetter level, BlockPos pos, BlockState state) {
    Place place = PLACE.get();
    place.level = level;
    place.pos = pos;
    place.state = state;
  }

  /** Forgets the block {@link #at} remembered, so no mesh region is kept alive. */
  static void done() {
    Place place = PLACE.get();
    place.level = null;
    place.pos = null;
    place.state = null;
  }

  /**
   * Paints {@code quad} with the snowy copy of its sprite, untinted (a tint becomes vertex colour
   * faded towards white). False when the sprite has no snowy copy (the quad is left as it was).
   */
  static boolean snow(MutableQuadView quad, FestiveSprites sprites) {
    TextureAtlasSprite source = sprites.blockSprites().find(quad);
    FestiveSprites.@Nullable SnowCopies copies = sprites.snowCopies(source);
    if (copies == null) {
      return false;
    }
    int tint = quad.tintIndex();
    repaint(quad, source, copies.snow());
    if (tint != NO_TINT) {
      int colour = SnowCover.mix(tintColour(tint), WHITE, SnowySpriteSource.coverage());
      quad.color(colour, colour, colour, colour);
      quad.tintIndex(NO_TINT);
    }
    return true;
  }

  /**
   * {@link #snow} for up-facing quads only, for blocks whose snow layer only shows at full cover
   * ({@code SnowyTopModel}, the leaves' snow cap): while the snow grows their tops fade to white
   * like the ground. Always true (other quads pass unchanged).
   */
  static boolean snowTop(MutableQuadView quad, FestiveSprites sprites) {
    if (quad.nominalFace() == Direction.UP) {
      snow(quad, sprites);
    }
    return true;
  }

  /** The biome colour of tint layer {@code tint} at the block {@link #at} names; white if none. */
  private static int tintColour(int tint) {
    if (SnowySpriteSource.coverage() >= 1.0F) {
      return WHITE;
    }
    Place place = PLACE.get();
    BlockAndTintGetter level = place.level;
    BlockPos pos = place.pos;
    BlockState state = place.state;
    if (level == null || pos == null || state == null) {
      return WHITE;
    }
    @Nullable BlockTintSource source =
        Minecraft.getInstance().getBlockColors().getTintSource(state, tint);
    return source == null ? WHITE : 0xFF000000 | source.colorInWorld(state, level, pos);
  }

  /**
   * Paints a side {@code quad} of a block with snow on top. Untinted: the whole sprite plus the
   * snowy edge along {@code side}, the sprite side at the top of the face. A tinted side overlay
   * (the grass fringe) fades to white whole, like the grass on top ({@link #snow}), so its biome
   * colour never shows a seam. One pass, nothing added. False when the sprite has no such copy (the
   * quad is left as it was).
   */
  static boolean edge(MutableQuadView quad, FestiveSprites sprites, SnowEdge.Side side) {
    TextureAtlasSprite source = sprites.blockSprites().find(quad);
    FestiveSprites.@Nullable SnowCopies copies = sprites.snowCopies(source);
    if (copies == null) {
      return false;
    }
    if (quad.tintIndex() != NO_TINT) {
      return copies.overlay() && snow(quad, sprites);
    }
    Material.@Nullable Baked copy = copies.edge(side);
    if (copy == null) {
      return false;
    }
    repaint(quad, source, copy);
    return true;
  }

  /**
   * Moves the quad's atlas UVs from {@code source} to the same place in {@code copy}. UVs are
   * clamped to the sprite: Fabric reads the pixels under them and throws past its edge.
   */
  static void repaint(MutableQuadView quad, TextureAtlasSprite source, Material.Baked copy) {
    float u0 = source.getU0();
    float v0 = source.getV0();
    float width = source.getU1() - u0;
    float height = source.getV1() - v0;
    for (int vertex = 0; vertex < 4; vertex++) {
      quad.uv(
          vertex,
          clampUnit((quad.u(vertex) - u0) / width),
          clampUnit((quad.v(vertex) - v0) / height));
    }
    SpriteBake.normalized(quad, copy, SpriteBake.layerOf(copy));
  }

  private static float clampUnit(float value) {
    return Math.max(0.0F, Math.min(1.0F, value));
  }

  /** The block being meshed; fields cleared by {@link #done}. */
  private static final class Place {
    private @Nullable BlockAndTintGetter level;
    private @Nullable BlockPos pos;
    private @Nullable BlockState state;
  }
}
