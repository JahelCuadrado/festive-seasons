package com.einsteinmods.festiveseasons.client.model;

import com.einsteinmods.festiveseasons.client.FestiveSeasonsState;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.client.model.loading.v1.wrapper.WrapperBlockStateModel;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.MutableQuadView;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadEmitter;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CrossCollisionBlock;
import net.minecraft.world.level.block.StainedGlassBlock;
import net.minecraft.world.level.block.StainedGlassPaneBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/**
 * Glass blocks and glass panes with white frost along the edges of the window they belong to: a
 * frost strip lies along each edge of a visible face whose neighbour across that edge is not the
 * same glass, so a big window gets frost only round its border. Runs only while a chunk section is
 * meshed, never per frame.
 *
 * <p>Full blocks frost every face vanilla shows ({@code HalfTransparentBlock#skipRendering} hides
 * faces between the same glass). Panes frost the two wide faces of each piece they are made of (the
 * centre post and one arm per connection, as vanilla's {@code glass_pane_post}/{@code _side}
 * models), worked out once per state when the model is baked.
 *
 * <p>Strips never share a plane with the glass, the neighbour's frost or each other: strips along
 * the top and bottom edge sit 1/64 out of the face, strips along the left and right edge 2/64 (they
 * overlap at the corners); a neighbouring glass of another kind puts its own strips on the other
 * side of the shared face.
 *
 * <p>Cost per glass block of a rebuilt section: up to six neighbour reads for the visible faces and
 * four per visible face for its edges; no allocation.
 */
final class FrostedGlassModel extends WrapperBlockStateModel {
  /** Out of the face, strips along the top and bottom edges. */
  private static final float ACROSS_OFFSET = 1.0F / 64.0F;

  /** Out of the face, strips along the left and right edges (one step further: corner overlap). */
  private static final float ALONG_OFFSET = 2.0F / 64.0F;

  /** A pane is 2/16 thick, centred: its wide faces sit this far in from the block boundary. */
  private static final float PANE_INSET = 7.0F / 16.0F;

  private static final float PANE_FAR = 9.0F / 16.0F;
  private static final int WHITE = -1;
  private static final Direction[] HORIZONTAL = {
    Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST
  };

  private static final int BOTTOM = 0;
  private static final int TOP = 1;
  private static final int LEFT = 2;
  private static final int RIGHT = 3;

  private final FestiveSprites sprites;

  /** Pane pieces: face, then left and right ends in {@code square} units; null for full blocks. */
  private final Direction @Nullable [] paneFaces;

  private final float @Nullable [] paneLeft;
  private final float @Nullable [] paneRight;

  private FrostedGlassModel(
      BlockStateModel wrapped,
      FestiveSprites sprites,
      Direction @Nullable [] paneFaces,
      float @Nullable [] paneLeft,
      float @Nullable [] paneRight) {
    super(wrapped);
    this.sprites = sprites;
    this.paneFaces = paneFaces;
    this.paneLeft = paneLeft;
    this.paneRight = paneRight;
  }

  static BlockStateModel block(BlockStateModel model, FestiveSprites sprites) {
    return new FrostedGlassModel(model, sprites, null, null, null);
  }

  /**
   * A glass pane state: the post's face on every side without an arm, and both wide faces of every
   * arm, from the block boundary to the post.
   */
  static BlockStateModel pane(BlockStateModel model, BlockState state, FestiveSprites sprites) {
    List<Direction> faces = new ArrayList<>();
    List<Float> lefts = new ArrayList<>();
    List<Float> rights = new ArrayList<>();
    for (Direction face : HORIZONTAL) {
      if (!state.getValue(CrossCollisionBlock.PROPERTY_BY_DIRECTION.get(face))) {
        faces.add(face);
        lefts.add(PANE_INSET);
        rights.add(PANE_FAR);
      }
      // The arms running along this face: towards its left end (clockwise) and its right end.
      if (state.getValue(CrossCollisionBlock.PROPERTY_BY_DIRECTION.get(face.getClockWise()))) {
        faces.add(face);
        lefts.add(0.0F);
        rights.add(PANE_INSET);
      }
      if (state.getValue(
          CrossCollisionBlock.PROPERTY_BY_DIRECTION.get(face.getCounterClockWise()))) {
        faces.add(face);
        lefts.add(PANE_FAR);
        rights.add(1.0F);
      }
    }
    float[] left = new float[lefts.size()];
    float[] right = new float[rights.size()];
    for (int index = 0; index < left.length; index++) {
      left[index] = lefts.get(index);
      right[index] = rights.get(index);
    }
    return new FrostedGlassModel(model, sprites, faces.toArray(Direction[]::new), left, right);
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
    if (!FestiveSeasonsState.look().frostedGlass()) {
      return;
    }
    LevelTreeView view = LevelTreeView.over(level);
    Block block = state.getBlock();
    int x = pos.getX();
    int y = pos.getY();
    int z = pos.getZ();
    Direction[] faces = paneFaces;
    float[] lefts = paneLeft;
    float[] rights = paneRight;
    if (faces == null || lefts == null || rights == null) {
      for (Direction face : Direction.values()) {
        if (cullTest.test(face)) {
          continue;
        }
        BlockState facing =
            view.blockAt(x + face.getStepX(), y + face.getStepY(), z + face.getStepZ());
        if (!sameWindow(facing.getBlock(), block) && !facing.isSolidRender()) {
          emitFace(emitter, view, block, x, y, z, face, 0.0F, 1.0F, 0.0F);
        }
      }
      return;
    }
    for (int index = 0; index < faces.length; index++) {
      emitFace(
          emitter, view, block, x, y, z, faces[index], lefts[index], rights[index], PANE_INSET);
    }
  }

  @Override
  public @Nullable Object createGeometryKey(
      BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random) {
    // Strips depend on the neighbours, so the geometry cannot be shared between positions.
    return FestiveSeasonsState.look().frostedGlass()
        ? null
        : wrapped.createGeometryKey(level, pos, state, random);
  }

  /** Frost strips on the part {@code left..right} of {@code face}, {@code inset} in from it. */
  private void emitFace(
      QuadEmitter emitter,
      LevelTreeView view,
      Block block,
      int x,
      int y,
      int z,
      Direction face,
      float left,
      float right,
      float inset) {
    Direction up = up(face);
    Direction leftward = leftward(face);
    if (!sameBlock(view, block, x, y, z, up.getOpposite())) {
      strip(emitter, face, left, right, inset - ACROSS_OFFSET, BOTTOM);
    }
    if (!sameBlock(view, block, x, y, z, up)) {
      strip(emitter, face, left, right, inset - ACROSS_OFFSET, TOP);
    }
    // Side edges only where the face reaches the block boundary (a pane arm, a full face).
    if (left == 0.0F && !sameBlock(view, block, x, y, z, leftward)) {
      strip(emitter, face, left, right, inset - ALONG_OFFSET, LEFT);
    }
    if (right == 1.0F && !sameBlock(view, block, x, y, z, leftward.getOpposite())) {
      strip(emitter, face, left, right, inset - ALONG_OFFSET, RIGHT);
    }
  }

  private static boolean sameBlock(
      LevelTreeView view, Block block, int x, int y, int z, Direction side) {
    return sameWindow(
        view.blockAt(x + side.getStepX(), y + side.getStepY(), z + side.getStepZ()).getBlock(),
        block);
  }

  /**
   * Glass of any colour belongs to the same window as long as it has the same shape (blocks with
   * blocks, panes with panes): frost then follows the outline of the whole window, not of each
   * colour inside it.
   */
  private static boolean sameWindow(Block neighbour, Block block) {
    return neighbour == block
        || (isGlassPane(neighbour)
            ? isGlassPane(block)
            : isGlassBlock(neighbour) && isGlassBlock(block));
  }

  /** Glass blocks this model frosts (same rule as {@code FestiveModels}). */
  static boolean isGlassBlock(Block block) {
    return block == Blocks.GLASS || block instanceof StainedGlassBlock;
  }

  /** Glass panes this model frosts (same rule as {@code FestiveModels}). */
  static boolean isGlassPane(Block block) {
    return block == Blocks.GLASS_PANE || block instanceof StainedGlassPaneBlock;
  }

  /**
   * One quad over {@code left..right} of the face, full height, textured with the frost strip
   * turned so that its frosted edge lies along {@code edge}; the part of the sprite shown follows
   * the quad's place on the face, so the pieces of a pane line up like one face.
   */
  private void strip(
      QuadEmitter emitter, Direction face, float left, float right, float depth, int edge) {
    emitter.square(face, left, 0.0F, right, 1.0F, depth);
    // square() vertex order: 0 = left top, 1 = left bottom, 2 = right bottom, 3 = right top.
    stripUv(emitter, 0, left, 1.0F, edge);
    stripUv(emitter, 1, left, 0.0F, edge);
    stripUv(emitter, 2, right, 0.0F, edge);
    stripUv(emitter, 3, right, 1.0F, edge);
    Material.Baked sprite = sprites.frostEdge();
    emitter.materialBake(sprite, MutableQuadView.BAKE_NORMALIZED);
    emitter.color(WHITE, WHITE, WHITE, WHITE);
    emitter.chunkLayer(ChunkSectionLayer.CUTOUT);
    emitter.emit();
  }

  /**
   * The sprite draws its frost along its bottom row; each edge turns it a quarter more (a rotation,
   * never a mirror). {@code across} runs left to right on the face, {@code height} bottom to top.
   */
  private static void stripUv(
      QuadEmitter emitter, int vertex, float across, float height, int edge) {
    switch (edge) {
      case BOTTOM -> emitter.uv(vertex, across, 1.0F - height);
      case TOP -> emitter.uv(vertex, 1.0F - across, height);
      case LEFT -> emitter.uv(vertex, 1.0F - height, 1.0F - across);
      default -> emitter.uv(vertex, height, across);
    }
  }

  /**
   * The world direction of the face's "top" in {@code QuadEmitter#square} units: up for the sides,
   * north on the top face (bottom runs south to north) and south on the bottom face.
   */
  private static Direction up(Direction face) {
    return switch (face) {
      case UP -> Direction.NORTH;
      case DOWN -> Direction.SOUTH;
      default -> Direction.UP;
    };
  }

  /** The world direction of the face's left end: west on top and bottom, clockwise on the sides. */
  private static Direction leftward(Direction face) {
    return face.getAxis() == Direction.Axis.Y ? Direction.WEST : face.getClockWise();
  }
}
