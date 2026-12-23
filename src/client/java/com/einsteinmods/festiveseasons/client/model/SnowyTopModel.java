package com.einsteinmods.festiveseasons.client.model;

import com.einsteinmods.festiveseasons.client.FestiveSeasonsState;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.client.model.loading.v1.wrapper.WrapperBlockStateModel;
import net.fabricmc.fabric.api.client.renderer.v1.Renderer;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.MutableMesh;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.MutableQuadView;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadEmitter;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadTransform;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.resources.model.SimpleModelWrapper;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.geometry.QuadCollection;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;

/**
 * Fences, walls, stairs and slabs with a thin layer of snow on their top surfaces when the block
 * above is air and snow reaches it by the ground's rule ({@link LevelTreeView#snowReachesGround}:
 * open sky, only trees or see-through blocks above), and snow hanging over the open edges like the
 * leaves' snow. The layer only shows at full cover (from 15 December); while the snow grows the
 * block's own tops fade to white like the ground ({@link SnowPaint#snowTop}).
 *
 * <p>The top surface comes from the baked model itself, once per state when it is baked: every
 * up-facing quad is written into a 16x16 height map (the highest wins), which is then cut into
 * rectangles of equal height. So the snow follows what is drawn (a fence's bars sit lower than its
 * post, a wall's low sides lower than its post), not the outline box, and resource packs too.
 *
 * <p>Snow sits 1/32 above each top surface and hangs 1/32 out of each open edge (as {@code
 * FestiveLeavesModel}), never in a vanilla plane. Cost per block of a rebuilt section: one read
 * above, then (only when it is air) one heightmap read, four block reads around when the top
 * reaches a block edge; while the snow grows one sprite lookup per top quad instead. No allocation.
 */
public final class SnowyTopModel extends WrapperBlockStateModel {
  private static final int GRID = 16;
  private static final float CELL = 1.0F / GRID;
  private static final float MIDDLE = 0.5F;
  private static final float SNOW_LIFT = 1.0F / 32.0F;
  private static final float SNOW_OVERHANG = 1.0F / 32.0F;

  /** A drop smaller than this (a fence post over its bars) gets a step face instead of a drip. */
  private static final float DRIP_MIN_DROP = 1.0F / 8.0F;

  /** The hanging snow strip shows this much of the side sprite (its snow is at most 5/16). */
  private static final float DRIP_HEIGHT = 6.0F / 16.0F;

  private static final float EMPTY = -1.0F;
  private static final int WHITE = -1;
  private static final long SEED = 42L;

  /** Edge kinds, two bits per side in {@link #edges}. */
  private static final int EDGE_NONE = 0;

  private static final int EDGE_DRIP = 1;

  /** The edge is on the block boundary: drips only when the neighbour there is air. */
  private static final int EDGE_BOUNDARY = 2;

  /**
   * A small step down (a fence post over its bars): a short snow face closes it, or the 1/16 of
   * bare post between the two snow levels shows as a strip of wood.
   */
  private static final int EDGE_STEP = 3;

  /** How far the step's snow face reaches down: past the lower snow, hidden below it. */
  private static final float STEP_HEIGHT = DRIP_MIN_DROP;

  private static final Direction[] HORIZONTAL = {
    Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST
  };

  private final FestiveSprites sprites;

  private final QuadTransform paintTops = this::paintTop;

  /** Per rectangle: min x, min z, max x, max z (block units) and the top height. */
  private final float[] boxes;

  /**
   * Per rectangle: the kind of each side, two bits per horizontal direction ({@code edgeShift}).
   */
  private final int[] edges;

  /** Value of {@link #swingingSnow} when no snowy gate is being opened or closed. */
  private static final int NOT_SWINGING = -1;

  /**
   * While the client changes a snowy gate, its open sides; otherwise {@link #NOT_SWINGING}. Block
   * changes only reach the client level on the render thread, and only it reads this.
   */
  private static int swingingSnow = NOT_SWINGING;

  /** A fence gate: its snow also goes into {@link #collectParts} while it swings. */
  private final boolean gate;

  private SnowyTopModel(
      BlockStateModel wrapped, FestiveSprites sprites, float[] boxes, int[] edges, boolean gate) {
    super(wrapped);
    this.gate = gate;
    this.sprites = sprites;
    this.boxes = boxes;
    this.edges = edges;
  }

  /** Wraps {@code model}, or returns it as is when it has no top surface to snow on. */
  static BlockStateModel wrap(BlockStateModel model, FestiveSprites sprites) {
    return wrap(model, sprites, null);
  }

  /** A fence gate whose leaves meet halfway along {@code across}: no snow box spans both. */
  static BlockStateModel wrapGate(
      BlockStateModel model, FestiveSprites sprites, Direction.Axis across) {
    return wrap(model, sprites, across);
  }

  private static BlockStateModel wrap(
      BlockStateModel model, FestiveSprites sprites, Direction.@Nullable Axis leaves) {
    float[] heights = topHeights(model);
    List<float[]> rectangles = new ArrayList<>();
    List<Integer> kinds = new ArrayList<>();
    cut(heights, rectangles, kinds);
    if (rectangles.isEmpty()) {
      return model;
    }
    if (leaves != null) {
      splitInTheMiddle(leaves, rectangles, kinds);
    }
    float[] boxes = new float[rectangles.size() * 5];
    int[] edges = new int[rectangles.size()];
    for (int index = 0; index < rectangles.size(); index++) {
      System.arraycopy(rectangles.get(index), 0, boxes, index * 5, 5);
      edges[index] = kinds.get(index);
    }
    return new SnowyTopModel(model, sprites, boxes, edges, leaves != null);
  }

  /**
   * Called when the client level changes the block at {@code pos} to {@code state}: remembers a
   * gate that has snow on it until {@link #gateChanged}, because an animation mod takes the gate's
   * parts in between without saying which gate they are for.
   */
  public static void gateChanging(ClientLevel level, BlockPos pos, BlockState state) {
    swingingSnow = NOT_SWINGING;
    if (!(state.getBlock() instanceof FenceGateBlock) || !FestiveSeasonsState.look().snowyRoofs()) {
      return;
    }
    LevelTreeView view = LevelTreeView.over(level);
    int x = pos.getX();
    int y = pos.getY();
    int z = pos.getZ();
    if (view.blockAt(x, y + 1, z).isAir()
        && SnowSettling.hasSnow(view.snowReachesGround(x, y + 1, z), pos)) {
      swingingSnow = openSides(view, x, y, z);
    }
  }

  /** The block change {@link #gateChanging} announced is over. */
  public static void gateChanged() {
    swingingSnow = NOT_SWINGING;
  }

  /**
   * Fancy World Animations hides a gate while it swings and draws the first part of its model
   * instead (its {@code FenceGateAnimation}, built inside {@code ClientLevel#sendBlockUpdated}):
   * the snow has to be in that very part, or it vanishes for the length of the swing (user,
   * 2026-12-22). Only then does this allocate; anyone else gets the wrapped model's parts.
   */
  @Override
  public void collectParts(RandomSource random, List<BlockStateModelPart> parts) {
    int first = parts.size();
    wrapped.collectParts(random, parts);
    if (gate && swingingSnow != NOT_SWINGING && parts.size() > first) {
      parts.set(first, withSnow(parts.get(first), swingingSnow));
    }
  }

  /** {@code part} with the snow layer, or with whitened tops while the snow still grows. */
  private BlockStateModelPart withSnow(BlockStateModelPart part, int openSides) {
    boolean layer = SnowySpriteSource.coverage() >= 1.0F;
    MutableMesh mesh = Renderer.get().mutableMesh();
    QuadEmitter emitter = mesh.emitter();
    for (Direction side : Direction.values()) {
      copy(part.getQuads(side), emitter, !layer);
    }
    copy(part.getQuads(null), emitter, !layer);
    if (layer) {
      for (int index = 0; index < edges.length; index++) {
        emitBox(emitter, index, edges[index], openSides);
      }
    }
    QuadCollection.Builder quads = new QuadCollection.Builder();
    mesh.forEach(
        quad -> quads.addUnculledFace(quad.toBakedQuad(sprites.blockSprites().find(quad))));
    return new SimpleModelWrapper(
        quads.build(), part.useAmbientOcclusion(), part.particleMaterial());
  }

  private void copy(List<BakedQuad> quads, QuadEmitter emitter, boolean whitenTops) {
    for (BakedQuad quad : quads) {
      emitter.fromBakedQuad(quad);
      if (whitenTops) {
        SnowPaint.snowTop(emitter, sprites);
      }
      emitter.emit();
    }
  }

  @Override
  public void emitQuads(
      QuadEmitter emitter,
      BlockAndTintGetter level,
      BlockPos pos,
      BlockState state,
      RandomSource random,
      Predicate<@Nullable Direction> cullTest) {
    if (!FestiveSeasonsState.look().snowyRoofs()) {
      wrapped.emitQuads(emitter, level, pos, state, random, cullTest);
      return;
    }
    LevelTreeView view = LevelTreeView.over(level);
    int x = pos.getX();
    int y = pos.getY();
    int z = pos.getZ();
    // Outdoors by the ground's own rule: air above, then only trees or see-through blocks.
    if (!view.blockAt(x, y + 1, z).isAir()
        || !SnowSettling.hasSnow(view.snowReachesGround(x, y + 1, z), pos)) {
      wrapped.emitQuads(emitter, level, pos, state, random, cullTest);
      return;
    }
    if (SnowySpriteSource.coverage() < 1.0F) {
      // While the snow grows the tops fade to white with the ground; the layer comes at full cover.
      SnowPaint.at(level, pos, state);
      emitter.pushTransform(paintTops);
      wrapped.emitQuads(emitter, level, pos, state, random, cullTest);
      emitter.popTransform();
      SnowPaint.done();
      return;
    }
    wrapped.emitQuads(emitter, level, pos, state, random, cullTest);
    int openSides = -1;
    for (int index = 0; index < edges.length; index++) {
      int kinds = edges[index];
      if (openSides < 0 && hasBoundary(kinds)) {
        openSides = openSides(view, x, y, z);
      }
      emitBox(emitter, index, kinds, Math.max(openSides, 0));
    }
  }

  @Override
  public @Nullable Object createGeometryKey(
      BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random) {
    // The snow depends on the blocks around, so the geometry cannot be shared between positions.
    return FestiveSeasonsState.look().snowyRoofs()
        ? null
        : wrapped.createGeometryKey(level, pos, state, random);
  }

  private void emitBox(QuadEmitter emitter, int index, int kinds, int openSides) {
    int base = index * 5;
    float minX = boxes[base];
    float minZ = boxes[base + 1];
    float maxX = boxes[base + 2];
    float maxZ = boxes[base + 3];
    float height = boxes[base + 4];
    int drips = 0;
    int steps = 0;
    for (Direction side : HORIZONTAL) {
      int kind = (kinds >> edgeShift(side)) & 3;
      if (kind == EDGE_DRIP || (kind == EDGE_BOUNDARY && (openSides & bit(side)) != 0)) {
        drips |= bit(side);
      } else if (kind == EDGE_STEP) {
        steps |= bit(side);
      }
    }
    int faces = drips | steps;
    float west = minX - overhang(faces, Direction.WEST);
    float east = maxX + overhang(faces, Direction.EAST);
    float north = minZ - overhang(faces, Direction.NORTH);
    float south = maxZ + overhang(faces, Direction.SOUTH);
    float top = height + SNOW_LIFT;
    // UP square: left/right run west to east, bottom/top run south to north.
    emitter.square(Direction.UP, west, 1.0F - south, east, 1.0F - north, 1.0F - top);
    // Sprite over the block's own top square (u west to east, v north to south), the overhang
    // clamped to the sprite's edge: UVs outside the sprite break Fabric's translucency check.
    emitter.uv(0, unit(west), unit(north));
    emitter.uv(1, unit(west), unit(south));
    emitter.uv(2, unit(east), unit(south));
    emitter.uv(3, unit(east), unit(north));
    finish(emitter, sprites.snowTop());
    emitter.emit();
    for (Direction side : HORIZONTAL) {
      if ((faces & bit(side)) == 0) {
        continue;
      }
      float bottom = Math.max(0.0F, top - ((drips & bit(side)) != 0 ? DRIP_HEIGHT : STEP_HEIGHT));
      // Side squares: "left" starts at the clockwise neighbour; depth is in from the side.
      float depth;
      float left;
      float right;
      switch (side) {
        case NORTH -> {
          depth = north;
          left = 1.0F - east;
          right = 1.0F - west;
        }
        case SOUTH -> {
          depth = 1.0F - south;
          left = west;
          right = east;
        }
        case WEST -> {
          depth = west;
          left = north;
          right = south;
        }
        default -> {
          depth = 1.0F - east;
          left = 1.0F - south;
          right = 1.0F - north;
        }
      }
      emitter.square(side, left, bottom, right, top, depth);
      // The sprite's top rows hold the snow: map its top to the snow line, u along the edge.
      float shown = top - bottom;
      emitter.uv(0, unit(left), 0.0F);
      emitter.uv(1, unit(left), shown);
      emitter.uv(2, unit(right), shown);
      emitter.uv(3, unit(right), 0.0F);
      finish(emitter, sprites.snowSide());
      emitter.emit();
    }
  }

  private boolean paintTop(MutableQuadView quad) {
    return SnowPaint.snowTop(quad, sprites);
  }

  private static float unit(float coordinate) {
    return Math.clamp(coordinate, 0.0F, 1.0F);
  }

  private static void finish(QuadEmitter emitter, Material.Baked sprite) {
    SpriteBake.normalized(emitter, sprite, ChunkSectionLayer.CUTOUT);
    emitter.color(WHITE, WHITE, WHITE, WHITE);
  }

  private static int openSides(LevelTreeView view, int x, int y, int z) {
    int open = 0;
    for (Direction side : HORIZONTAL) {
      if (view.blockAt(x + side.getStepX(), y, z + side.getStepZ()).isAir()) {
        open |= bit(side);
      }
    }
    return open;
  }

  private static boolean hasBoundary(int kinds) {
    for (Direction side : HORIZONTAL) {
      if (((kinds >> edgeShift(side)) & 3) == EDGE_BOUNDARY) {
        return true;
      }
    }
    return false;
  }

  private static int bit(Direction side) {
    return 1 << side.get2DDataValue();
  }

  private static int edgeShift(Direction side) {
    return side.get2DDataValue() * 2;
  }

  private static float overhang(int drips, Direction side) {
    return (drips & bit(side)) != 0 ? SNOW_OVERHANG : 0.0F;
  }

  // --- Baking: height map and rectangles (once per state per resource reload) ------------------

  /** Highest up-facing quad over each 1/16 cell, or {@link #EMPTY}; index {@code z * 16 + x}. */
  private static float[] topHeights(BlockStateModel model) {
    float[] heights = new float[GRID * GRID];
    Arrays.fill(heights, EMPTY);
    List<BlockStateModelPart> parts = new ArrayList<>();
    model.collectParts(RandomSource.create(SEED), parts);
    for (BlockStateModelPart part : parts) {
      addTops(part.getQuads(Direction.UP), heights);
      addTops(part.getQuads(null), heights);
    }
    return heights;
  }

  private static void addTops(List<BakedQuad> quads, float[] heights) {
    for (BakedQuad quad : quads) {
      if (quad.direction() != Direction.UP) {
        continue;
      }
      float minX = 1.0F;
      float minZ = 1.0F;
      float maxX = 0.0F;
      float maxZ = 0.0F;
      for (int vertex = 0; vertex < BakedQuad.VERTEX_COUNT; vertex++) {
        Vector3fc position = quad.position(vertex);
        minX = Math.min(minX, position.x());
        minZ = Math.min(minZ, position.z());
        maxX = Math.max(maxX, position.x());
        maxZ = Math.max(maxZ, position.z());
      }
      float height = quad.position(0).y();
      int fromX = cell(minX);
      int toX = cell(maxX);
      int fromZ = cell(minZ);
      int toZ = cell(maxZ);
      for (int z = fromZ; z < toZ; z++) {
        for (int x = fromX; x < toX; x++) {
          heights[z * GRID + x] = Math.max(heights[z * GRID + x], height);
        }
      }
    }
  }

  private static int cell(float coordinate) {
    return Math.clamp(Math.round(coordinate * GRID), 0, GRID);
  }

  /**
   * Cuts the height map into rectangles of equal height and equal edge kinds: runs along each row
   * that share a height and the kinds of their north and south cells, merged down the rows while
   * span, height and west/east kinds match (a merged rectangle keeps the north kind of its first
   * row and takes the south kind of its last).
   */
  private static void cut(float[] heights, List<float[]> rectangles, List<Integer> kinds) {
    // Open rectangle per start column of the previous row: index into rectangles, or -1.
    int[] openFrom = new int[GRID];
    int[] previous = new int[GRID];
    Arrays.fill(previous, -1);
    for (int z = 0; z < GRID; z++) {
      Arrays.fill(openFrom, -1);
      int x = 0;
      while (x < GRID) {
        float height = heights[z * GRID + x];
        if (height == EMPTY) {
          x++;
          continue;
        }
        int north = cellEdge(heights, x, z, 0, -1);
        int south = cellEdge(heights, x, z, 0, 1);
        int end = x + 1;
        while (end < GRID
            && heights[z * GRID + end] == height
            && cellEdge(heights, end, z, 0, -1) == north
            && cellEdge(heights, end, z, 0, 1) == south) {
          end++;
        }
        int west = cellEdge(heights, x, z, -1, 0);
        int east = cellEdge(heights, end - 1, z, 1, 0);
        int edgeKinds =
            (north << edgeShift(Direction.NORTH))
                | (south << edgeShift(Direction.SOUTH))
                | (west << edgeShift(Direction.WEST))
                | (east << edgeShift(Direction.EAST));
        int above = previous[x];
        float[] rectangle = above < 0 ? null : rectangles.get(above);
        int sides = (west << edgeShift(Direction.WEST)) | (east << edgeShift(Direction.EAST));
        int sideMask = (3 << edgeShift(Direction.WEST)) | (3 << edgeShift(Direction.EAST));
        int southMask = 3 << edgeShift(Direction.SOUTH);
        if (rectangle != null
            && north == EDGE_NONE
            && rectangle[2] == end * CELL
            && rectangle[4] == height
            && (kinds.get(above) & sideMask) == sides) {
          // Same span and height straight below: grow it a row; it now ends at this row's south.
          rectangle[3] = (z + 1) * CELL;
          kinds.set(above, (kinds.get(above) & ~southMask) | (south << edgeShift(Direction.SOUTH)));
          openFrom[x] = above;
        } else {
          rectangles.add(new float[] {x * CELL, z * CELL, end * CELL, (z + 1) * CELL, height});
          kinds.add(edgeKinds);
          openFrom[x] = rectangles.size() - 1;
        }
        x = end;
      }
      System.arraycopy(openFrom, 0, previous, 0, GRID);
    }
  }

  /** Cuts every rectangle that spans the middle of the block along {@code axis} in two. */
  private static void splitInTheMiddle(
      Direction.Axis axis, List<float[]> rectangles, List<Integer> kinds) {
    int low = axis == Direction.Axis.X ? 0 : 1;
    int high = low + 2;
    Direction lowSide = axis == Direction.Axis.X ? Direction.WEST : Direction.NORTH;
    int whole = rectangles.size();
    for (int index = 0; index < whole; index++) {
      float[] first = rectangles.get(index);
      if (first[low] >= MIDDLE || first[high] <= MIDDLE) {
        continue;
      }
      float[] second = first.clone();
      first[high] = MIDDLE;
      second[low] = MIDDLE;
      int kind = kinds.get(index);
      kinds.set(index, kind & ~(3 << edgeShift(lowSide.getOpposite())));
      rectangles.add(second);
      kinds.add(kind & ~(3 << edgeShift(lowSide)));
    }
  }

  /** Kind of the side of cell {@code x, z} towards {@code dx, dz}. */
  private static int cellEdge(float[] heights, int x, int z, int dx, int dz) {
    int nextX = x + dx;
    int nextZ = z + dz;
    if (nextX < 0 || nextX >= GRID || nextZ < 0 || nextZ >= GRID) {
      return EDGE_BOUNDARY;
    }
    float drop = heights[z * GRID + x] - heights[nextZ * GRID + nextX];
    if (drop >= DRIP_MIN_DROP) {
      return EDGE_DRIP;
    }
    return drop > 0.0F ? EDGE_STEP : EDGE_NONE;
  }
}
