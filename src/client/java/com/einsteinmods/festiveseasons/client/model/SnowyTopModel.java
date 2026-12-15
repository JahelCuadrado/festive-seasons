package com.einsteinmods.festiveseasons.client.model;

import com.einsteinmods.festiveseasons.client.FestiveSeasonsState;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.client.model.loading.v1.wrapper.WrapperBlockStateModel;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.MutableQuadView;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadEmitter;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;

/**
 * Fences, walls, stairs and slabs with a thin layer of snow on their top surfaces when the block
 * above is air open to the sky (outdoors: never indoors or under a roof), and snow hanging over the
 * open edges like the leaves' snow.
 *
 * <p>The top surface comes from the baked model itself, once per state when it is baked: every
 * up-facing quad is written into a 16x16 height map (the highest wins), which is then cut into
 * rectangles of equal height. So the snow follows what is drawn (a fence's bars sit lower than its
 * post, a wall's low sides lower than its post), not the outline box, and resource packs too.
 *
 * <p>Snow sits 1/32 above each top surface and hangs 1/32 out of each open edge (as {@code
 * FestiveLeavesModel}), never in a vanilla plane. Cost per block of a rebuilt section: one read
 * above, then (only when it is air) one sky light read there, four block reads around when the top
 * reaches a block edge; no allocation.
 */
final class SnowyTopModel extends WrapperBlockStateModel {
  private static final int GRID = 16;
  private static final float CELL = 1.0F / GRID;
  private static final float SNOW_LIFT = 1.0F / 32.0F;
  private static final float SNOW_OVERHANG = 1.0F / 32.0F;

  /** A drop smaller than this (a fence post over its bars) keeps snow on both, without a drip. */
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

  private static final Direction[] HORIZONTAL = {
    Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST
  };

  private final FestiveSprites sprites;

  /** Per rectangle: min x, min z, max x, max z (block units) and the top height. */
  private final float[] boxes;

  /**
   * Per rectangle: the kind of each side, two bits per horizontal direction ({@code edgeShift}).
   */
  private final int[] edges;

  private SnowyTopModel(
      BlockStateModel wrapped, FestiveSprites sprites, float[] boxes, int[] edges) {
    super(wrapped);
    this.sprites = sprites;
    this.boxes = boxes;
    this.edges = edges;
  }

  /** Wraps {@code model}, or returns it as is when it has no top surface to snow on. */
  static BlockStateModel wrap(BlockStateModel model, FestiveSprites sprites) {
    float[] heights = topHeights(model);
    List<float[]> rectangles = new ArrayList<>();
    List<Integer> kinds = new ArrayList<>();
    cut(heights, rectangles, kinds);
    if (rectangles.isEmpty()) {
      return model;
    }
    float[] boxes = new float[rectangles.size() * 5];
    int[] edges = new int[rectangles.size()];
    for (int index = 0; index < rectangles.size(); index++) {
      System.arraycopy(rectangles.get(index), 0, boxes, index * 5, 5);
      edges[index] = kinds.get(index);
    }
    return new SnowyTopModel(model, sprites, boxes, edges);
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
    if (!FestiveSeasonsState.look().snowyRoofs()) {
      return;
    }
    LevelTreeView view = LevelTreeView.over(level);
    int x = pos.getX();
    int y = pos.getY();
    int z = pos.getZ();
    // Outdoors only: air above that sees the sky (a stair under a roof stays bare).
    if (!view.blockAt(x, y + 1, z).isAir() || !view.seesSky(x, y + 1, z)) {
      return;
    }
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
    for (Direction side : HORIZONTAL) {
      int kind = (kinds >> edgeShift(side)) & 3;
      if (kind == EDGE_DRIP || (kind == EDGE_BOUNDARY && (openSides & bit(side)) != 0)) {
        drips |= bit(side);
      }
    }
    float west = minX - overhang(drips, Direction.WEST);
    float east = maxX + overhang(drips, Direction.EAST);
    float north = minZ - overhang(drips, Direction.NORTH);
    float south = maxZ + overhang(drips, Direction.SOUTH);
    float top = height + SNOW_LIFT;
    // UP square: left/right run west to east, bottom/top run south to north.
    emitter.square(Direction.UP, west, 1.0F - south, east, 1.0F - north, 1.0F - top);
    // Sprite over the block's own top square (u west to east, v north to south), the overhang
    // clamped to the sprite's edge: UVs outside the sprite break Fabric's translucency check.
    emitter.uv(0, unit(west), unit(north));
    emitter.uv(1, unit(west), unit(south));
    emitter.uv(2, unit(east), unit(south));
    emitter.uv(3, unit(east), unit(north));
    finish(emitter, sprites.snowTop(), MutableQuadView.BAKE_NORMALIZED);
    emitter.emit();
    float bottom = Math.max(0.0F, top - DRIP_HEIGHT);
    for (Direction side : HORIZONTAL) {
      if ((drips & bit(side)) == 0) {
        continue;
      }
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
      finish(emitter, sprites.snowSide(), MutableQuadView.BAKE_NORMALIZED);
      emitter.emit();
    }
  }

  private static float unit(float coordinate) {
    return Math.clamp(coordinate, 0.0F, 1.0F);
  }

  private static void finish(QuadEmitter emitter, Material.Baked sprite, int bakeFlags) {
    emitter.materialBake(sprite, bakeFlags);
    emitter.color(WHITE, WHITE, WHITE, WHITE);
    emitter.chunkLayer(ChunkSectionLayer.CUTOUT);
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

  /** Kind of the side of cell {@code x, z} towards {@code dx, dz}. */
  private static int cellEdge(float[] heights, int x, int z, int dx, int dz) {
    int nextX = x + dx;
    int nextZ = z + dz;
    if (nextX < 0 || nextX >= GRID || nextZ < 0 || nextZ >= GRID) {
      return EDGE_BOUNDARY;
    }
    float next = heights[nextZ * GRID + nextX];
    return heights[z * GRID + x] - next >= DRIP_MIN_DROP ? EDGE_DRIP : EDGE_NONE;
  }
}
