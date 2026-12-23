package com.einsteinmods.festiveseasons.client.model;

import com.einsteinmods.festiveseasons.client.FestiveLook;
import com.einsteinmods.festiveseasons.client.FestiveSeasonsState;
import com.einsteinmods.festiveseasons.core.FenceCobwebs;
import com.einsteinmods.festiveseasons.core.SnowStyle;
import com.einsteinmods.festiveseasons.core.TinselColour;
import com.einsteinmods.festiveseasons.core.TreeDecorations;
import com.einsteinmods.festiveseasons.core.TrunkResolver;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.client.model.loading.v1.wrapper.WrapperBlockStateModel;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.MutableQuadView;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadEmitter;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadTransform;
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
 * <p>Two snow styles. "Snow cap": a cap over the top that hangs a little over the open sides, only
 * on leaves with air above where snow lands ({@link LevelTreeView#snowLands}: open to the sky, not
 * a hot biome). "Snowy leaves", like Bedrock: the whole tree turns white, inner and lower leaves
 * too, wherever nothing but leaves stands above ({@link LevelTreeView#snowReachesThroughTrees});
 * every quad is repainted with a snowy copy of its own sprite ({@link SnowPaint}, fading to white
 * as the days go by); it works for resource-pack and modded leaves too.
 *
 * <p>Cost per leaf of a rebuilt section: snowy leaves, one heightmap and one biome read; snow cap,
 * one block read above, then (only when it is air) one sky light read there and four block reads
 * for its sides; with decorated trees on, four neighbour reads, and only for a leaf with an open
 * side (lights and tinsel go by row, known once the trunk is) a trunk walk of at most {@link
 * TrunkResolver#MAX_STEPS} steps: measured under 1 µs per walked leaf on real vanilla trees ({@code
 * WholeTreeGameTest}, server block reads, an upper bound). No allocation: the block cursor is per
 * thread.
 *
 * <p>Overlay quads never share a plane with vanilla's or with each other (memory of the Redstone
 * Kit flicker): snow cap 1/32, lights 3/64, tinsel 5/64 (over everything, as real tinsel is draped
 * last).
 *
 * <p>Extra quads per decorated leaf: at most one per open side for the lights plus one per open
 * side on a tinsel row; the four sides together at most eight, an outer leaf usually one to three.
 */
final class FestiveLeavesModel extends WrapperBlockStateModel {
  private static final float SNOW_DEPTH = -1.0F / 32.0F;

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

  /** Paints vanilla's own quads with snow (snowy-leaves style); built once, no capture per call. */
  private final QuadTransform paintSnow = this::paintSnow;

  private final QuadTransform paintTops = this::paintTop;

  private final boolean decorable;
  private final int distance;

  FestiveLeavesModel(BlockStateModel wrapped, BlockState state, FestiveSprites sprites) {
    super(wrapped);
    this.sprites = sprites;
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
    FestiveLook look = FestiveSeasonsState.look();
    if (!look.dressesLeaves()) {
      wrapped.emitQuads(emitter, level, pos, state, random, cullTest);
      return;
    }
    LevelTreeView view = LevelTreeView.over(level);
    int x = pos.getX();
    int y = pos.getY();
    int z = pos.getZ();
    if (look.snowyLeaves()
        && look.snowStyle() == SnowStyle.SNOWY_LEAVES
        && SnowSettling.hasSnow(
            view.snowReachesThroughTrees(x, y, z) || view.snowReachesGround(x, y + 1, z), pos)) {
      // The second rule only runs under a roof: glass right on the leaves does not stop the snow.
      // Like Bedrock: the whole tree white, inner leaves too; only a real roof keeps it green.
      SnowPaint.at(level, pos, state);
      emitter.pushTransform(paintSnow);
      wrapped.emitQuads(emitter, level, pos, state, random, cullTest);
      emitter.popTransform();
      SnowPaint.done();
    } else {
      // Cheapest first: the block read, then the sky light only for air.
      boolean cap =
          look.snowyLeaves()
              && view.blockAt(x, y + 1, z).isAir()
              && view.snowLands(x, y + 1, z)
              && SnowSettling.hasSnow(view.snowReachesGround(x, y + 1, z), pos);
      if (cap && SnowySpriteSource.coverage() < 1.0F) {
        // While the snow grows the top fades to white like the ground; the cap at full cover.
        SnowPaint.at(level, pos, state);
        emitter.pushTransform(paintTops);
        wrapped.emitQuads(emitter, level, pos, state, random, cullTest);
        emitter.popTransform();
        SnowPaint.done();
      } else {
        wrapped.emitQuads(emitter, level, pos, state, random, cullTest);
        if (cap) {
          emitSnow(emitter, view, x, y, z);
        }
      }
    }
    boolean spooky = look.halloween().spookyTrees();
    if ((look.decoratedTrees() || spooky) && decorable) {
      // Cheapest first: the open sides, and the trunk walk only for a leaf with one (inner leaves
      // of a canopy never pay for it). Lights and tinsel go by row, known once the trunk is.
      int openSides = openSides(view, x, y, z);
      if (openSides == 0) {
        return;
      }
      long trunk = TrunkResolver.resolve(view, x, y, z, distance);
      int percent = spooky ? look.halloween().treePercent() : look.treePercent();
      if (!TreeDecorations.isDecorated(trunk, percent)) {
        return;
      }
      if (!spooky && TreeDecorations.hasLights(trunk, y)) {
        emitLights(emitter, openSides, sprites.lights(TreeDecorations.lightLayout(x, z)));
      }
      if (spooky && TreeDecorations.hasTinsel(trunk, y)) {
        emitCobwebs(emitter, x, y, z, openSides);
      } else if (look.tinsel() && TreeDecorations.hasTinsel(trunk, y)) {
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
   * Snowy-leaves style, on vanilla's quads (and any a resource pack adds, such as bushy leaves):
   * each takes the snowy copy of its own sprite ({@link SnowPaint#snow}); a quad without one stays
   * as it is.
   */
  private boolean paintTop(MutableQuadView quad) {
    return SnowPaint.snowTop(quad, sprites);
  }

  private boolean paintSnow(MutableQuadView quad) {
    SnowPaint.snow(quad, sprites);
    return true;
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
  private void emitLights(QuadEmitter emitter, int openSides, Material.Baked lights) {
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
      finish(emitter, lights, WHITE);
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

  /**
   * Halloween: a small web in a top corner ({@code leaf_cobweb_*}) on a few open sides of a tinsel
   * row ({@link TreeDecorations#hasCobweb}), in the tinsel's plane: never both at once.
   */
  private void emitCobwebs(QuadEmitter emitter, int x, int y, int z, int openSides) {
    for (Direction side : HORIZONTAL) {
      if ((openSides & bit(side)) != 0
          && TreeDecorations.hasCobweb(x, y, z, side.get3DDataValue())) {
        int layout = FenceCobwebs.layout(x, y + side.get3DDataValue(), z);
        overlay(emitter, side, TINSEL_DEPTH, sprites.leafCobweb(layout), WHITE);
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
    SpriteBake.normalized(emitter, sprite, ChunkSectionLayer.CUTOUT);
    emitter.color(colour, colour, colour, colour);
  }
}
