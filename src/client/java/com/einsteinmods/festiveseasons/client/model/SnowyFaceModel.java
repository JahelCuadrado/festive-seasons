package com.einsteinmods.festiveseasons.client.model;

import com.einsteinmods.festiveseasons.client.FestiveSeasonsState;
import com.einsteinmods.festiveseasons.core.SnowEdge;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.client.model.loading.v1.wrapper.WrapperBlockStateModel;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.MutableQuadView;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadEmitter;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadTransform;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.AbstractCauldronBlock;
import net.minecraft.world.level.block.BaseRailBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BrittleIceBlock;
import net.minecraft.world.level.block.BrushableBlock;
import net.minecraft.world.level.block.ComposterBlock;
import net.minecraft.world.level.block.CopperBulbBlock;
import net.minecraft.world.level.block.DaylightDetectorBlock;
import net.minecraft.world.level.block.DiodeBlock;
import net.minecraft.world.level.block.DirectionalBlock;
import net.minecraft.world.level.block.FarmlandBlock;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.RedstoneLampBlock;
import net.minecraft.world.level.block.RedstoneWireBlock;
import net.minecraft.world.level.block.RespawnAnchorBlock;
import net.minecraft.world.level.block.SculkSensorBlock;
import net.minecraft.world.level.block.SculkShriekerBlock;
import net.minecraft.world.level.block.SegmentableBlock;
import net.minecraft.world.level.block.SnowyBlock;
import net.minecraft.world.level.block.piston.PistonHeadBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.PistonType;
import org.jspecify.annotations.Nullable;

/**
 * The top of any block snow lands on ({@link LevelTreeView#snowReachesGround}: open sky or only
 * trees above) painted with snow: vanilla's flat, full-width top quad takes the snowy copy of its
 * own sprite ({@link SnowPaint}), so stone, sand, planks or a path all turn white in their own
 * pattern, and grass fades from its biome colour to white as the days go by. Sides get the snowy
 * edge of vanilla's snowy grass side along their top ({@link SnowPaint#edge}); blocks lying down
 * (logs, hay) turn their side textures, so they take a copy with the edge along the side of the
 * texture that lands on top. Grass blocks, podzol and mycelium once the snow covers everything take
 * vanilla's snowy grass side instead ({@code grass_block_snow}, the sprite vanilla uses when a snow
 * layer lies on them) and lose the grass side's tinted overlay. One pass, no quad added.
 * See-through blocks standing on the block (glass, fences, walls) do not keep the snow off ({@link
 * LevelTreeView#snowReachesGround}).
 *
 * <p>Wraps only states whose baked model has an up-facing quad. Cost per wrapped block of a rebuilt
 * section, only while snowy roofs are on: the top's cull test (free, vanilla computes it anyway);
 * only for a visible top one heightmap read and one sprite lookup per top quad. No allocation.
 * Never per frame.
 */
final class SnowyFaceModel extends WrapperBlockStateModel {
  private static final int NO_TINT = -1;
  private static final float FLAT = 1.0E-4F;
  private static final long BAKE_SEED = 42L;

  private final FestiveSprites sprites;

  /** Grass block, podzol or mycelium: sides turn snowy at full cover. */
  private final boolean groundSides;

  /** Hopper, composter or cauldron: only the rim is a top. */
  private final boolean rimOnly;

  private final QuadTransform paint = this::paint;

  private SnowyFaceModel(
      BlockStateModel wrapped, FestiveSprites sprites, boolean groundSides, boolean rimOnly) {
    super(wrapped);
    this.sprites = sprites;
    this.groundSides = groundSides;
    this.rimOnly = rimOnly;
  }

  /** Ground blocks whose sides turn snowy, without snow already on them (vanilla's own look). */
  static boolean isGround(BlockState state) {
    Block block = state.getBlock();
    return (block == Blocks.GRASS_BLOCK || block == Blocks.PODZOL || block == Blocks.MYCELIUM)
        && !state.getValue(SnowyBlock.SNOWY);
  }

  /**
   * {@code model} wrapped when it has a top to snow on, else {@code model} itself. Snow blocks,
   * snow layers and powder snow are already white; leaf litter and flower beds ({@code
   * SegmentableBlock}) keep their colours whatever their number of pieces, like other flowers.
   */
  static BlockStateModel wrap(BlockStateModel model, BlockState state, FestiveSprites sprites) {
    Block block = state.getBlock();
    if (block == Blocks.SNOW
        || block == Blocks.SNOW_BLOCK
        || block == Blocks.POWDER_SNOW
        || staysBare(state)
        || block instanceof SegmentableBlock
        || !hasTop(model)) {
      return model;
    }
    return new SnowyFaceModel(model, sprites, isGround(state), isOpenContainer(state));
  }

  /** Blocks that give light from their whole top: white snow would hide the glow. */
  private static final Set<Block> GLOWING =
      Set.of(
          Blocks.GLOWSTONE,
          Blocks.SEA_LANTERN,
          Blocks.SHROOMLIGHT,
          Blocks.OCHRE_FROGLIGHT,
          Blocks.VERDANT_FROGLIGHT,
          Blocks.PEARLESCENT_FROGLIGHT,
          Blocks.MAGMA_BLOCK);

  /**
   * Blocks whose top tells the player something (power, light, charge, moisture, a sticky piston's
   * slime, sand worth brushing, ice about to break) or glows: they stay bare, or the snow would
   * hide it (user, 2026-12-22). Lecterns too: their only flat top is the foot, below the bare desk.
   * By class, never by tag: models are baked before any world binds the tags, so rails turned
   * white.
   */
  static boolean staysBare(BlockState state) {
    Block block = state.getBlock();
    return block instanceof BaseRailBlock
        || block instanceof RedstoneWireBlock
        || block instanceof DiodeBlock
        || block instanceof DaylightDetectorBlock
        || block instanceof RedstoneLampBlock
        || block instanceof CopperBulbBlock
        || block instanceof RespawnAnchorBlock
        || block instanceof SculkSensorBlock
        || block instanceof SculkShriekerBlock
        || block instanceof BrushableBlock
        || block instanceof LecternBlock
        || block instanceof BrittleIceBlock
        || isStickyPistonUp(state)
        || block instanceof FarmlandBlock
        || GLOWING.contains(block);
  }

  /** A sticky piston facing up, or its extended head: its slime tells it from a plain piston. */
  private static boolean isStickyPistonUp(BlockState state) {
    Block block = state.getBlock();
    boolean sticky =
        block == Blocks.STICKY_PISTON
            || (block == Blocks.PISTON_HEAD
                && state.getValue(PistonHeadBlock.TYPE) == PistonType.STICKY);
    return sticky && state.getValue(DirectionalBlock.FACING) == Direction.UP;
  }

  /** Open containers: snow lies on their rim, not on the floor or contents inside. */
  private static boolean isOpenContainer(BlockState state) {
    Block block = state.getBlock();
    return block instanceof HopperBlock
        || block instanceof ComposterBlock
        || block instanceof AbstractCauldronBlock;
  }

  /** True when the baked model has an up-facing quad, culled or not. Once per state at bake. */
  private static boolean hasTop(BlockStateModel model) {
    List<BlockStateModelPart> parts = new ArrayList<>();
    model.collectParts(RandomSource.create(BAKE_SEED), parts);
    for (BlockStateModelPart part : parts) {
      if (!part.getQuads(Direction.UP).isEmpty()) {
        return true;
      }
      for (var quad : part.getQuads(null)) {
        if (quad.direction() == Direction.UP) {
          return true;
        }
      }
    }
    return false;
  }

  @Override
  public void emitQuads(
      QuadEmitter emitter,
      BlockAndTintGetter level,
      BlockPos pos,
      BlockState state,
      RandomSource random,
      Predicate<@Nullable Direction> cullTest) {
    // Cheapest first: a top hidden under a full block never shows snow.
    if (!FestiveSeasonsState.look().snowyRoofs()
        || cullTest.test(Direction.UP)
        || !SnowSettling.hasSnow(
            LevelTreeView.over(level).snowReachesGround(pos.getX(), pos.getY() + 1, pos.getZ()),
            pos)) {
      wrapped.emitQuads(emitter, level, pos, state, random, cullTest);
      return;
    }
    SnowPaint.at(level, pos, state);
    emitter.pushTransform(paint);
    wrapped.emitQuads(emitter, level, pos, state, random, cullTest);
    emitter.popTransform();
    SnowPaint.done();
  }

  @Override
  public @Nullable Object createGeometryKey(
      BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random) {
    // The snow depends on the sky above, so the geometry cannot be shared between positions.
    return FestiveSeasonsState.look().snowyRoofs()
        ? null
        : wrapped.createGeometryKey(level, pos, state, random);
  }

  /**
   * The top mixed towards snow; sides with the snowy edge along their top, except ground sides at
   * full cover, which take vanilla's snowy grass side and lose their grass overlay.
   */
  private boolean paint(MutableQuadView quad) {
    if (quad.tag() == FrostedGlassModel.FROST_TAG) {
      return true;
    }
    if (rimOnly ? isRim(quad) : isTop(quad)) {
      SnowPaint.snow(quad, sprites);
      return true;
    }
    if (!groundSides || SnowySpriteSource.coverage() < 1.0F) {
      SnowEdge.@Nullable Side side = topSide(quad);
      if (side != null) {
        SnowPaint.edge(quad, sprites, side);
      }
      return true;
    }
    Direction face = quad.nominalFace();
    if (face == null
        || face.getAxis() == Direction.Axis.Y
        || !OverlayQuads.isCubeFace(quad, face)) {
      return true;
    }
    if (quad.tintIndex() != NO_TINT) {
      return false;
    }
    paintGroundSide(quad, face, sprites.groundSnowSide());
    return true;
  }

  /**
   * The snowy grass side over a full side face; UVs from the position, as a full-block face has
   * them, so the sprite is never mirrored.
   */
  private static void paintGroundSide(MutableQuadView quad, Direction face, Material.Baked side) {
    for (int vertex = 0; vertex < 4; vertex++) {
      float x = quad.x(vertex);
      float y = quad.y(vertex);
      float z = quad.z(vertex);
      switch (face) {
        case NORTH -> quad.uv(vertex, 1.0F - x, 1.0F - y);
        case SOUTH -> quad.uv(vertex, x, 1.0F - y);
        case WEST -> quad.uv(vertex, z, 1.0F - y);
        default -> quad.uv(vertex, 1.0F - z, 1.0F - y);
      }
    }
    SpriteBake.normalized(quad, side, SpriteBake.layerOf(side));
    quad.tintIndex(NO_TINT);
  }

  /**
   * For a full side face of the block, the side of its texture that lies at the top of the face:
   * {@code TOP} when the texture stands upright, another side when the block lies down (a log or
   * hay bale on its side turns its textures), so the snowy edge always lands on the face's top.
   * Null for partial sides (a slab's) and the top and bottom, which keep their look.
   */
  private static SnowEdge.@Nullable Side topSide(MutableQuadView quad) {
    Direction face = quad.nominalFace();
    if (face == null
        || face.getAxis() == Direction.Axis.Y
        || !OverlayQuads.isCubeFace(quad, face)) {
      return null;
    }
    float middle = 0.0F;
    for (int vertex = 0; vertex < 4; vertex++) {
      middle += quad.y(vertex) / 4.0F;
    }
    // From the bottom edge of the face to its top edge, in texture space.
    float du = 0.0F;
    float dv = 0.0F;
    for (int vertex = 0; vertex < 4; vertex++) {
      float sign = quad.y(vertex) > middle ? 1.0F : -1.0F;
      du += sign * quad.u(vertex);
      dv += sign * quad.v(vertex);
    }
    if (Math.abs(dv) >= Math.abs(du)) {
      return dv < 0.0F ? SnowEdge.Side.TOP : SnowEdge.Side.BOTTOM;
    }
    return du < 0.0F ? SnowEdge.Side.LEFT : SnowEdge.Side.RIGHT;
  }

  /** True for a quad facing up at the very top of the block, however narrow. */
  private static boolean isRim(MutableQuadView quad) {
    return quad.nominalFace() == Direction.UP && OverlayQuads.isCubeFace(quad, Direction.UP);
  }

  /**
   * True for a flat quad facing up across the whole block (any height: a full block's top, a dirt
   * path's, a carpet's). Smaller tops (a lantern's, a pot's) keep their look.
   */
  private static boolean isTop(MutableQuadView quad) {
    if (quad.nominalFace() != Direction.UP) {
      return false;
    }
    float y = quad.y(0);
    float minX = 1.0F;
    float maxX = 0.0F;
    float minZ = 1.0F;
    float maxZ = 0.0F;
    for (int vertex = 0; vertex < 4; vertex++) {
      if (Math.abs(quad.y(vertex) - y) > FLAT) {
        return false;
      }
      minX = Math.min(minX, quad.x(vertex));
      maxX = Math.max(maxX, quad.x(vertex));
      minZ = Math.min(minZ, quad.z(vertex));
      maxZ = Math.max(maxZ, quad.z(vertex));
    }
    return minX < FLAT && maxX > 1.0F - FLAT && minZ < FLAT && maxZ > 1.0F - FLAT;
  }
}
