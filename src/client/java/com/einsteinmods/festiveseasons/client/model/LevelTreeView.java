package com.einsteinmods.festiveseasons.client.model;

import com.einsteinmods.festiveseasons.TreeBlocks;
import com.einsteinmods.festiveseasons.core.TreeView;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import org.jspecify.annotations.Nullable;

/**
 * {@link TreeView} over the blocks a chunk mesh is built from. One instance per meshing thread
 * (reused, so a lookup allocates nothing); reads blocks as {@link TreeBlocks} does.
 */
final class LevelTreeView implements TreeView {
  private static final ThreadLocal<LevelTreeView> PER_THREAD =
      ThreadLocal.withInitial(LevelTreeView::new);

  /** How far above a block a log may be and still count as its tree. */
  private static final int TREE_REACH = 16;

  /**
   * How far above a block of the section being meshed every renderer's level still shows the real
   * blocks: Sodium's ({@code LevelSlice#NEIGHBOR_BLOCK_RADIUS}, 0.9.2) is air past two. Anything
   * higher is read from the client level, like the heightmap it is compared with.
   */
  private static final int MESH_REACH = 2;

  private final BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
  private BlockAndTintGetter level = BlockAndTintGetter.EMPTY;

  private LevelTreeView() {}

  static LevelTreeView over(BlockAndTintGetter level) {
    LevelTreeView view = PER_THREAD.get();
    view.level = level;
    return view;
  }

  /** The block at {@code x, y, z}, through the reused cursor. */
  BlockState blockAt(int x, int y, int z) {
    return level.getBlockState(cursor.set(x, y, z));
  }

  /**
   * True when {@code x, y, z} sees the sky straight up: vanilla's {@code
   * BlockAndLightGetter#canSeeSky}, sky light at its maximum, which only a column with nothing
   * light-blocking above keeps (any roof, and leaves too, dim it by at least one). Read from the
   * light engine like vanilla's own block lighting at mesh time; a change in sky light marks the
   * section dirty ({@code ClientChunkCache#onLightUpdate}), so a new roof re-meshes the blocks
   * below.
   */
  boolean seesSky(int x, int y, int z) {
    return level.canSeeSky(cursor.set(x, y, z));
  }

  /** True when snow lands on {@code x, y, z}: a snowy dimension and it sees the sky. */
  boolean snowLands(int x, int y, int z) {
    return snowyDimension() && seesSky(x, y, z);
  }

  /**
   * True when snow reaches {@code x, y, z} through the trees: above it stands nothing but leaves,
   * or the highest block that is not a leaf is a log within {@link #TREE_REACH} blocks (a branch or
   * the trunk of the same tree), in a {@link #snowyDimension}. A roof of any other block keeps it
   * bare. Reads vanilla's {@code MOTION_BLOCKING_NO_LEAVES} heightmap (sent to the client with
   * every chunk), then only under such a block one block read. No allocation.
   */
  boolean snowReachesThroughTrees(int x, int y, int z) {
    ClientLevel world = snowyWorld();
    return world != null && isOpenAbove(world, x, y, y - 1, z, highestBlock(world, x, z));
  }

  /**
   * {@link #snowReachesThroughTrees} for the top of the block below {@code x, y, z}, where
   * see-through blocks standing on it (glass, fences, walls, panes: anything that is not a solid
   * cube) do not count as a roof: the ground keeps its snow round and under them (user,
   * 2026-12-21). Water, lava and waterlogged blocks do count: beds of rivers and lakes stay bare.
   * Walks up through such blocks, at most {@link #TREE_REACH}; usually no read at all (air above),
   * else one block read per block walked.
   */
  boolean snowReachesGround(int x, int y, int z) {
    ClientLevel world = snowyWorld();
    return world != null && snowReachesGround(world, x, y, z, highestBlock(world, x, z));
  }

  /** {@link #snowReachesGround} as if the column's highest block were at {@code blocker}. */
  boolean snowReachesGround(ClientLevel world, int x, int y, int z, int blocker) {
    int top = y - 1;
    while (top + 1 - y < TREE_REACH) {
      BlockState above =
          top + 1 - y < MESH_REACH
              ? blockAt(x, top + 1, z)
              : world.getBlockState(cursor.set(x, top + 1, z));
      if (!above.getFluidState().isEmpty()) {
        // Water, lava or a waterlogged block: a river or lake bed stays bare.
        return false;
      }
      if (above.isAir() || above.isSolidRender()) {
        break;
      }
      top++;
    }
    return isOpenAbove(world, x, y, top, z, blocker);
  }

  /**
   * True when the column's highest block ({@code blocker}) is no roof for {@code y}: it is not
   * above {@code top} (the see-through blocks standing there may count in the heightmap), or it is
   * a log within {@link #TREE_REACH} of {@code y}.
   */
  private boolean isOpenAbove(ClientLevel world, int x, int y, int top, int z, int blocker) {
    return blocker <= top
        || (blocker - y <= TREE_REACH
            && world.getBlockState(cursor.set(x, blocker, z)).is(BlockTags.LOGS));
  }

  /** The client's level where snow belongs ({@link SnowyDimension}), else null. */
  private static @Nullable ClientLevel snowyWorld() {
    ClientLevel world = Minecraft.getInstance().level;
    return world == null || !SnowyDimension.is(world.dimensionType()) ? null : world;
  }

  private static int highestBlock(ClientLevel world, int x, int z) {
    return world.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1;
  }

  /**
   * True where the mod's snow and frost belong ({@link SnowyDimension}): the Overworld in vanilla
   * (not the Nether or the End). Every biome there gets snow, deserts and jungles too (user,
   * 2026-12-21). No allocation, no block or biome read.
   */
  static boolean snowyDimension() {
    return SnowyDimension.current();
  }

  @Override
  public int treeDistance(int x, int y, int z) {
    return TreeBlocks.treeDistance(blockAt(x, y, z));
  }
}
