package com.einsteinmods.festiveseasons;

import com.einsteinmods.festiveseasons.core.TreeView;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Block states in the terms of {@link TreeView}, as vanilla's leaf decay reads them. */
public final class TreeBlocks {
  private TreeBlocks() {}

  /**
   * Mirrors {@code LeavesBlock#getOptionalDistanceAt} without its {@code OptionalInt}: {@link
   * TreeView#LOG} for logs, a leaf's distance, or {@link TreeView#NOT_TREE}.
   */
  public static int treeDistance(BlockState state) {
    if (state.is(BlockTags.PREVENTS_NEARBY_LEAF_DECAY)) {
      return TreeView.LOG;
    }
    return state.hasProperty(LeavesBlock.DISTANCE)
        ? state.getValue(LeavesBlock.DISTANCE)
        : TreeView.NOT_TREE;
  }
}
