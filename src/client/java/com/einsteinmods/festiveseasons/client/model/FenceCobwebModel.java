package com.einsteinmods.festiveseasons.client.model;

import com.einsteinmods.festiveseasons.client.FestiveSeasonsState;
import com.einsteinmods.festiveseasons.core.FenceCobwebs;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.client.model.loading.v1.wrapper.WrapperBlockStateModel;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadEmitter;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/**
 * Halloween cobwebs between some fence posts ({@link FenceCobwebs}): a web fills the gap from one
 * post to the next, so each fence block draws the half on its arm (post centre to block edge) of
 * the web in the gap on that side. Each side of the fence gets its own one-sided face just in front
 * of the rails ({@link #DEPTH}, 0.1 px off their 7-9/16 faces, so never coplanar): a web in the
 * middle plane hid behind the rails and showed only as loose specks (showcase v23). The posts
 * (6-10/16) still stand in front of the web's ends. Purely visual: the fence keeps its shape and
 * collision. Only chunk meshing changes ({@link #collectParts} is untouched). Cost: up to four
 * hashes per fence per chunk rebuild, at most eight quads.
 */
final class FenceCobwebModel extends WrapperBlockStateModel {
  private static final float PIXEL = 1.0F / 16.0F;
  private static final float BOTTOM = PIXEL;
  private static final float TOP = 15.0F * PIXEL;
  private static final float MIDDLE = 0.5F;

  /** Distance of each face from its side of the block: 0.1 px outside the rails (7-9/16). */
  private static final float DEPTH = 6.9F * PIXEL;

  private final FestiveSprites sprites;
  private final boolean west;
  private final boolean east;
  private final boolean north;
  private final boolean south;

  private FenceCobwebModel(
      BlockStateModel wrapped,
      FestiveSprites sprites,
      boolean west,
      boolean east,
      boolean north,
      boolean south) {
    super(wrapped);
    this.sprites = sprites;
    this.west = west;
    this.east = east;
    this.north = north;
    this.south = south;
  }

  /** Wraps a fence model, or returns it as is when the fence has no arms. */
  static BlockStateModel wrap(BlockStateModel model, BlockState state, FestiveSprites sprites) {
    boolean west = state.getValue(FenceBlock.WEST);
    boolean east = state.getValue(FenceBlock.EAST);
    boolean north = state.getValue(FenceBlock.NORTH);
    boolean south = state.getValue(FenceBlock.SOUTH);
    if (!west && !east && !north && !south) {
      return model;
    }
    return new FenceCobwebModel(model, sprites, west, east, north, south);
  }

  @Override
  public void emitQuads(
      QuadEmitter emitter,
      BlockAndTintGetter level,
      BlockPos pos,
      BlockState state,
      RandomSource random,
      Predicate<@Nullable Direction> cullTest) {
    wrapped.emitQuads(emitter, level, pos, state, random, cullTest);
    if (!FestiveSeasonsState.look().halloween().fenceCobwebs()) {
      return;
    }
    int x = pos.getX();
    int y = pos.getY();
    int z = pos.getZ();
    // The web sprite spans one gap: u 0 at the west (north) post, 0.5 at the block edge, 1 at the
    // east (south) post. The east arm holds the first half of its gap's web, the west arm the
    // second half of the web in the gap to the west.
    if (east && FenceCobwebs.westEast(x, y, z)) {
      westEastSheet(emitter, MIDDLE, 1.0F, 0.0F, web(x, y, z));
    }
    if (west && FenceCobwebs.westEast(x - 1, y, z)) {
      westEastSheet(emitter, 0.0F, MIDDLE, MIDDLE, web(x - 1, y, z));
    }
    if (south && FenceCobwebs.northSouth(x, y, z)) {
      northSouthSheet(emitter, MIDDLE, 1.0F, 0.0F, web(x, y, z));
    }
    if (north && FenceCobwebs.northSouth(x, y, z - 1)) {
      northSouthSheet(emitter, 0.0F, MIDDLE, MIDDLE, web(x, y, z - 1));
    }
  }

  private Material.Baked web(int x, int y, int z) {
    return sprites.fenceCobweb(FenceCobwebs.layout(x, y, z));
  }

  /**
   * Both faces of a sheet from {@code min} to {@code max} along x, the sprite from {@code u} to
   * {@code u + 0.5}. Square coordinates run from the clockwise neighbour (north faces start at the
   * east), so the north face's u runs backwards: both sides show the same web, as real silk.
   */
  private static void westEastSheet(
      QuadEmitter emitter, float min, float max, float u, Material.Baked web) {
    sheet(emitter, Direction.SOUTH, min, max, u, u + MIDDLE, web);
    sheet(emitter, Direction.NORTH, 1.0F - max, 1.0F - min, u + MIDDLE, u, web);
  }

  /** As {@link #westEastSheet}, along z. */
  private static void northSouthSheet(
      QuadEmitter emitter, float min, float max, float u, Material.Baked web) {
    sheet(emitter, Direction.WEST, min, max, u, u + MIDDLE, web);
    sheet(emitter, Direction.EAST, 1.0F - max, 1.0F - min, u + MIDDLE, u, web);
  }

  private static void sheet(
      QuadEmitter emitter,
      Direction side,
      float left,
      float right,
      float u0,
      float u1,
      Material.Baked web) {
    OverlayQuads.square(emitter, side, left, BOTTOM, right, TOP, DEPTH, web, u0, PIXEL, u1, TOP);
    emitter.emit();
  }

  @Override
  public @Nullable Object createGeometryKey(
      BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random) {
    // Only some gaps carry a web, so geometry cannot be shared between positions then.
    return FestiveSeasonsState.look().halloween().fenceCobwebs()
        ? null
        : wrapped.createGeometryKey(level, pos, state, random);
  }
}
