package com.einsteinmods.festiveseasons.client.model;

import com.einsteinmods.festiveseasons.TreeBlocks;
import com.einsteinmods.festiveseasons.core.TreeView;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/**
 * {@link TreeView} over the blocks a chunk mesh is built from. One instance per meshing thread
 * (reused, so a lookup allocates nothing); reads blocks as {@link TreeBlocks} does.
 */
final class LevelTreeView implements TreeView {
  private static final ThreadLocal<LevelTreeView> PER_THREAD =
      ThreadLocal.withInitial(LevelTreeView::new);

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

  @Override
  public int treeDistance(int x, int y, int z) {
    return TreeBlocks.treeDistance(blockAt(x, y, z));
  }
}
