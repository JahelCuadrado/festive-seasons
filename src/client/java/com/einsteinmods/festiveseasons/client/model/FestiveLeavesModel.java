package com.einsteinmods.festiveseasons.client.model;

import com.einsteinmods.festiveseasons.client.FestiveLook;
import com.einsteinmods.festiveseasons.client.FestiveSeasonsState;
import com.einsteinmods.festiveseasons.core.SnowStyle;
import com.einsteinmods.festiveseasons.core.TinselColour;
import com.einsteinmods.festiveseasons.core.TreeDecorations;
import com.einsteinmods.festiveseasons.core.TrunkResolver;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.client.model.loading.v1.wrapper.WrapperBlockStateModel;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.MutableQuadView;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadEmitter;
import net.fabricmc.fabric.api.util.TriState;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/**
 * Leaves with snow on top when they are outdoors and, on decorated trees, lights and tinsel swags
 * on their open sides (never underneath: a leaf seen from below stays vanilla). Adds quads after
 * vanilla's own ({@code FabricBlockStateModel#emitQuads}); runs only while a chunk section is
 * meshed (worker threads), never per frame.
 *
 * <p>Snow needs air above that sees the sky ({@link LevelTreeView#seesSky}): leaves under a roof,
 * under an overhang or under other leaves stay green. Two styles: a snow cap over the top that
 * hangs a little over the open sides, or "snowy leaves", where the top of the leaf itself looks
 * white (a white copy of the leaf's own pattern just above its top) with a short white fringe at
 * the top of its open sides.
 *
 * <p>Cost per leaf of a rebuilt section: one block read above for the snow, then (only when it is
 * air) one sky light read there and four block reads for its sides; with decorated trees on, four
 * neighbour reads, and only for a leaf with an open side (lights and tinsel go by row, known once
 * the trunk is) a trunk walk of at most {@link TrunkResolver#MAX_STEPS} steps: measured under 1 µs
 * per walked leaf on real vanilla trees ({@code WholeTreeGameTest}, server block reads, an upper
 * bound). No allocation: the block cursor is per thread.
 *
 * <p>Overlay quads never share a plane with vanilla's or with each other (memory of the Redstone
 * Kit flicker): snowy-leaves top and fringe 1/64 outside the leaf, snow cap 1/32, lights 3/64,
 * tinsel 5/64 (over everything, as real tinsel is draped last).
 *
 * <p>Extra quads per decorated leaf: at most one per open side for the lights plus one per open
 * side on a tinsel row; the four sides together at most eight, an outer leaf usually one to three.
 */
final class FestiveLeavesModel extends WrapperBlockStateModel {
  private static final float SNOW_DEPTH = -1.0F / 32.0F;

  /** Snowy-leaves style: the white top and fringe sit this far outside the leaf's faces. */
  private static final float SNOWY_LEAVES_DEPTH = -1.0F / 64.0F;

  /** The fringe reaches up to the white top's plane, so the two meet at the edge. */
  private static final float SNOWY_LEAVES_FRINGE_TOP = 1.0F - SNOWY_LEAVES_DEPTH;

  /**
   * Snow quads reach this far past the block edge on open sides, so the cap and the side strips
   * meet and close the corners instead of leaving a 1/32 slit of leaf between them.
   */
  private static final float SNOW_OVERHANG = 1.0F / 32.0F;

  private static final float LIGHTS_DEPTH = -3.0F / 64.0F;
  private static final float TINSEL_DEPTH = -5.0F / 64.0F;

  /**
   * Block light the tinsel never falls below: the glow of the tree's own lights caught by the foil,
   * so the swags still show softly at night. Daylight is brighter, so days are unchanged.
   */
  private static final int TINSEL_GLEAM_BLOCK_LIGHT = 7;

  private static final int TINSEL_GLEAM = LightCoordsUtil.pack(TINSEL_GLEAM_BLOCK_LIGHT, 0);
  private static final int WHITE = -1;
  private static final Direction[] HORIZONTAL = {
    Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST
  };

  private final FestiveSprites sprites;
  private final FestiveSprites.SnowyLeafSprites snowyLeafSprites;
  private final boolean decorable;
  private final int distance;

  FestiveLeavesModel(BlockStateModel wrapped, BlockState state, FestiveSprites sprites) {
    super(wrapped);
    this.sprites = sprites;
    this.snowyLeafSprites = sprites.snowyLeaves(state.getBlock());
    this.distance = state.getValue(LeavesBlock.DISTANCE);
    this.decorable =
        !state.getValue(LeavesBlock.PERSISTENT) && distance < LeavesBlock.DECAY_DISTANCE;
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
    FestiveLook look = FestiveSeasonsState.look();
    if (!look.dressesLeaves()) {
      return;
    }
    LevelTreeView view = LevelTreeView.over(level);
    int x = pos.getX();
    int y = pos.getY();
    int z = pos.getZ();
    // Cheapest first: the block read, then the sky light only for air.
    if (look.snowyLeaves() && view.blockAt(x, y + 1, z).isAir() && view.seesSky(x, y + 1, z)) {
      if (look.snowStyle() == SnowStyle.SNOWY_LEAVES) {
        emitSnowyLeaves(emitter, view, x, y, z);
      } else {
        emitSnow(emitter, view, x, y, z);
      }
    }
    if (look.decoratedTrees() && decorable) {
      // Cheapest first: the open sides, and the trunk walk only for a leaf with one (inner leaves
      // of a canopy never pay for it). Lights and tinsel go by row, known once the trunk is.
      int openSides = openSides(view, x, y, z);
      if (openSides == 0) {
        return;
      }
      long trunk = TrunkResolver.resolve(view, x, y, z, distance);
      if (!TreeDecorations.isDecorated(trunk, look.treePercent())) {
        return;
      }
      if (TreeDecorations.hasLights(trunk, y)) {
        emitLights(emitter, openSides, TreeDecorations.lightLayout(x, z));
      }
      if (look.tinsel() && TreeDecorations.hasTinsel(trunk, y)) {
        emitTinsel(emitter, x, y, z, openSides, TreeDecorations.tinselColour(trunk, y));
      }
    }
  }

  @Override
  public @Nullable Object createGeometryKey(
      BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random) {
    // Extra quads depend on the neighbours, so the geometry cannot be shared between positions.
    return FestiveSeasonsState.look().dressesLeaves()
        ? null
        : wrapped.createGeometryKey(level, pos, state, random);
  }

  private void emitSnow(QuadEmitter emitter, LevelTreeView view, int x, int y, int z) {
    int open = 0;
    for (Direction side : HORIZONTAL) {
      if (view.blockAt(x + side.getStepX(), y, z + side.getStepZ()).isAir()) {
        open |= bit(side);
      }
    }
    // UP square: left/right run west to east, bottom/top run south to north (MutableQuadView).
    emitter.square(
        Direction.UP,
        -overhang(open, Direction.WEST),
        -overhang(open, Direction.SOUTH),
        1.0F + overhang(open, Direction.EAST),
        1.0F + overhang(open, Direction.NORTH),
        SNOW_DEPTH);
    finish(emitter, sprites.snowTop(), WHITE);
    emitter.emit();
    for (Direction side : HORIZONTAL) {
      if ((open & bit(side)) != 0) {
        // Side squares start ("left") at the clockwise neighbour and end at the anticlockwise one;
        // the top reaches up to the cap.
        emitter.square(
            side,
            -overhang(open, side.getClockWise()),
            0.0F,
            1.0F + overhang(open, side.getCounterClockWise()),
            1.0F + SNOW_OVERHANG,
            SNOW_DEPTH);
        finish(emitter, sprites.snowSide(), WHITE);
        emitter.emit();
      }
    }
  }

  /**
   * Snowy-leaves style: the leaf's own pattern in white just above its top (same UVs as vanilla's
   * up face, u west to east and v north to south, so the white follows the leaf's cut-out holes),
   * and a white fringe on the top rows of each open side.
   */
  private void emitSnowyLeaves(QuadEmitter emitter, LevelTreeView view, int x, int y, int z) {
    overlay(emitter, Direction.UP, SNOWY_LEAVES_DEPTH, snowyLeafSprites.top(), WHITE);
    emitter.emit();
    for (Direction side : HORIZONTAL) {
      if (view.blockAt(x + side.getStepX(), y, z + side.getStepZ()).isAir()) {
        emitter.square(side, 0.0F, 0.0F, 1.0F, SNOWY_LEAVES_FRINGE_TOP, SNOWY_LEAVES_DEPTH);
        // Whole sprite over the side (v 0 at the top), a hair taller than the face.
        finish(emitter, snowyLeafSprites.side(), WHITE);
        emitter.emit();
      }
    }
  }

  private static int bit(Direction side) {
    return 1 << side.get2DDataValue();
  }

  private static float cornerReach(int open, Direction side) {
    return (open & bit(side)) != 0 ? -LIGHTS_DEPTH : 0.0F;
  }

  private static float overhang(int open, Direction side) {
    return (open & bit(side)) != 0 ? SNOW_OVERHANG : 0.0F;
  }

  /** {@link #bit} per horizontal side open to air (ornaments never hang under a leaf). */
  private static int openSides(LevelTreeView view, int x, int y, int z) {
    int mask = 0;
    for (Direction side : HORIZONTAL) {
      if (view.blockAt(x + side.getStepX(), y, z + side.getStepZ()).isAir()) {
        mask |= bit(side);
      }
    }
    return mask;
  }

  /**
   * One string on every open side, all at the same height, so a lit row reads as one string round
   * the tree. On an outer corner (the next side open too) the quad reaches out to meet the next
   * side's plane, {@link #LIGHTS_DEPTH} outside the block, so the wire turns the corner without a
   * gap; the whole sprite stretches over it (UVs stay 0..1).
   */
  private void emitLights(QuadEmitter emitter, int openSides, int layout) {
    for (Direction side : HORIZONTAL) {
      if ((openSides & bit(side)) == 0) {
        continue;
      }
      // Side squares start ("left") at the clockwise neighbour, like the snow strips.
      emitter.square(
          side,
          -cornerReach(openSides, side.getClockWise()),
          0.0F,
          1.0F + cornerReach(openSides, side.getCounterClockWise()),
          1.0F,
          LIGHTS_DEPTH);
      finish(emitter, sprites.lights(layout), WHITE);
      emitter.emissive(true);
      emitter.ambientOcclusion(TriState.FALSE);
      emitter.animated(true);
      emitter.emit();
    }
  }

  /**
   * One swag per open side: the sprite's sag starts and ends at the same height on both edges, so
   * neighbouring faces, round corners too, join into one drooping ring around the tree.
   */
  private void emitTinsel(
      QuadEmitter emitter, int x, int y, int z, int openSides, TinselColour colour) {
    for (Direction side : HORIZONTAL) {
      if ((openSides & bit(side)) != 0) {
        int layout = TreeDecorations.tinselLayout(x, y, z, side.get3DDataValue());
        overlay(emitter, side, TINSEL_DEPTH, sprites.tinsel(colour, layout), WHITE);
        emitter.minLightmap(TINSEL_GLEAM);
        emitter.animated(true);
        emitter.emit();
      }
    }
  }

  /** A full-face quad {@code depth} outside the block on {@code side}, cut out, tinted. */
  static void overlay(
      QuadEmitter emitter, Direction side, float depth, Material.Baked sprite, int colour) {
    emitter.square(side, 0.0F, 0.0F, 1.0F, 1.0F, depth);
    finish(emitter, sprite, colour);
  }

  /** Whole sprite over the current square, cut out, tinted. */
  private static void finish(QuadEmitter emitter, Material.Baked sprite, int colour) {
    emitter.uvUnitSquare();
    emitter.materialBake(sprite, MutableQuadView.BAKE_NORMALIZED);
    emitter.color(colour, colour, colour, colour);
    emitter.chunkLayer(ChunkSectionLayer.CUTOUT);
  }
}
