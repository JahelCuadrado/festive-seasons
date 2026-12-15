package com.einsteinmods.festiveseasons.client.model;

import com.einsteinmods.festiveseasons.client.FestiveSeasonsState;
import com.einsteinmods.festiveseasons.core.TreeDecorations;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.client.model.loading.v1.wrapper.WrapperBlockStateModel;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadEmitter;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.StairsShape;
import org.jspecify.annotations.Nullable;

/**
 * Strings of twinkling Christmas lights (the tree lights' bulbs and timing, see {@code garland()}
 * in {@code tools/make_textures.py}) along the top rail of fences and under the open front edge of
 * straight stairs. Where the strips go depends only on the state, so it is worked out once at bake
 * time; meshing reads one or two neighbours per strip (a strip shows only over air) and emits at
 * most four glowing quads per fence, one per stairs.
 *
 * <p>Planes, never coplanar with vanilla's or the roof snow ({@code SnowyTopModel}: 1/32 out): a
 * fence garland hangs 1/16 in front of the post (5/16 from the block side, the post's snow drip is
 * at 5.5/16), a stairs garland 3/64 in front of the step (its snow drip is at 2/64). This wrapper
 * sits inside the snow wrapper, which reads the top surface through it ({@code collectParts}).
 */
final class GarlandModel extends WrapperBlockStateModel {
  private static final float PIXEL = 1.0F / 16.0F;

  /** The garland sprites show their top six rows (the wire and the bulbs). */
  private static final float STRIP_HEIGHT = 6.0F * PIXEL;

  private static final float FENCE_DEPTH = 5.0F * PIXEL;
  private static final float FENCE_TOP = 15.0F * PIXEL;
  private static final float STAIRS_DEPTH = -3.0F / 64.0F;

  /** A bottom stairs' strip ends at the top of its 8-pixel step: 2 to 8 pixels up. */
  private static final float STAIRS_LOW_BOTTOM = 2.0F * PIXEL;

  private static final float HALF = 0.5F;

  private final FestiveSprites sprites;

  /** Per strip: the face it is drawn on. */
  private final Direction[] sides;

  /** Per strip: left, right, bottom, depth ({@code MutableQuadView#square}). */
  private final float[] shapes;

  /** Per strip: the block below the open side must be air too (stairs eaves). */
  private final boolean[] overhangs;

  private GarlandModel(
      BlockStateModel wrapped,
      FestiveSprites sprites,
      Direction[] sides,
      float[] shapes,
      boolean[] overhangs) {
    super(wrapped);
    this.sprites = sprites;
    this.sides = sides;
    this.shapes = shapes;
    this.overhangs = overhangs;
  }

  /** Wraps a fence or stairs model, or returns it as is when the state carries no garland. */
  static BlockStateModel wrap(BlockStateModel model, BlockState state, FestiveSprites sprites) {
    List<Direction> sides = new ArrayList<>();
    List<float[]> shapes = new ArrayList<>();
    List<Boolean> overhangs = new ArrayList<>();
    if (state.getBlock() instanceof FenceBlock) {
      fenceStrips(state, sides, shapes, overhangs);
    } else if (state.getBlock() instanceof StairBlock
        && state.getValue(StairBlock.SHAPE) == StairsShape.STRAIGHT) {
      // The front of the step: the side opposite the tall back (StairBlock#getShape).
      Direction front = state.getValue(StairBlock.FACING).getOpposite();
      float bottom =
          state.getValue(StairBlock.HALF) == Half.TOP ? 1.0F - STRIP_HEIGHT : STAIRS_LOW_BOTTOM;
      add(sides, shapes, overhangs, front, 0.0F, 1.0F, bottom, STAIRS_DEPTH, true);
    }
    if (sides.isEmpty()) {
      return model;
    }
    float[] packed = new float[shapes.size() * 4];
    boolean[] below = new boolean[overhangs.size()];
    for (int index = 0; index < shapes.size(); index++) {
      System.arraycopy(shapes.get(index), 0, packed, index * 4, 4);
      below[index] = overhangs.get(index);
    }
    return new GarlandModel(model, sprites, sides.toArray(Direction[]::new), packed, below);
  }

  /**
   * One strip on each side of each line of arms: both arms of a line make one strip across the
   * block, a single arm half of one from the post's centre (vanilla {@code fence_side}: rails at x
   * 7-9, the post at 6-10).
   */
  private static void fenceStrips(
      BlockState state, List<Direction> sides, List<float[]> shapes, List<Boolean> overhangs) {
    boolean west = state.getValue(FenceBlock.WEST);
    boolean east = state.getValue(FenceBlock.EAST);
    if (west || east) {
      float minX = west ? 0.0F : HALF;
      float maxX = east ? 1.0F : HALF;
      // Square coordinates run from the clockwise neighbour: north faces start at the east.
      add(
          sides,
          shapes,
          overhangs,
          Direction.NORTH,
          1.0F - maxX,
          1.0F - minX,
          bottom(),
          FENCE_DEPTH,
          false);
      add(sides, shapes, overhangs, Direction.SOUTH, minX, maxX, bottom(), FENCE_DEPTH, false);
    }
    boolean north = state.getValue(FenceBlock.NORTH);
    boolean south = state.getValue(FenceBlock.SOUTH);
    if (north || south) {
      float minZ = north ? 0.0F : HALF;
      float maxZ = south ? 1.0F : HALF;
      add(sides, shapes, overhangs, Direction.WEST, minZ, maxZ, bottom(), FENCE_DEPTH, false);
      add(
          sides,
          shapes,
          overhangs,
          Direction.EAST,
          1.0F - maxZ,
          1.0F - minZ,
          bottom(),
          FENCE_DEPTH,
          false);
    }
  }

  private static float bottom() {
    return FENCE_TOP - STRIP_HEIGHT;
  }

  private static void add(
      List<Direction> sides,
      List<float[]> shapes,
      List<Boolean> overhangs,
      Direction side,
      float left,
      float right,
      float bottom,
      float depth,
      boolean overhang) {
    sides.add(side);
    shapes.add(new float[] {left, right, bottom, depth});
    overhangs.add(overhang);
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
    if (!FestiveSeasonsState.look().garlands()) {
      return;
    }
    LevelTreeView view = LevelTreeView.over(level);
    int x = pos.getX();
    int y = pos.getY();
    int z = pos.getZ();
    int layout = TreeDecorations.lightLayout(x, z);
    for (int index = 0; index < sides.length; index++) {
      Direction side = sides[index];
      int nextX = x + side.getStepX();
      int nextZ = z + side.getStepZ();
      if (!view.blockAt(nextX, y, nextZ).isAir()
          || (overhangs[index] && !view.blockAt(nextX, y - 1, nextZ).isAir())) {
        continue;
      }
      int base = index * 4;
      float left = shapes[base];
      float right = shapes[base + 1];
      float bottom = shapes[base + 2];
      OverlayQuads.square(
          emitter,
          side,
          left,
          bottom,
          right,
          bottom + STRIP_HEIGHT,
          shapes[base + 3],
          sprites.garland(layout),
          left,
          0.0F,
          right,
          STRIP_HEIGHT);
      OverlayQuads.glow(emitter);
      emitter.emit();
    }
  }

  @Override
  public @Nullable Object createGeometryKey(
      BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random) {
    // Strips depend on the blocks around, so the geometry cannot be shared between positions.
    return FestiveSeasonsState.look().garlands()
        ? null
        : wrapped.createGeometryKey(level, pos, state, random);
  }
}
