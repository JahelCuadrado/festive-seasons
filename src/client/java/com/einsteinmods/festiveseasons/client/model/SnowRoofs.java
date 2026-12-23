package com.einsteinmods.festiveseasons.client.model;

import com.einsteinmods.festiveseasons.client.FestiveLook;
import com.einsteinmods.festiveseasons.client.FestiveSeasonsState;
import java.util.function.Predicate;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Rebuilds the ground below a roof that was just placed or taken away. Snow stops at the highest
 * block of the column ({@link LevelTreeView#snowReachesGround}), but vanilla only rebuilds sections
 * within one block of a change ({@code LevelExtractor#setBlocksDirty}) or where the light changed,
 * and glass changes no light: without this, the ground under a new high glass roof kept its snow
 * until something else rebuilt it. Also tells {@link SnowSettling} which blocks the roof covered or
 * uncovered, so their snow changes after a while.
 *
 * <p>Cost: per block change on the client, two tag checks; only when the column's highest block
 * changed, one heightmap read and one block read per block down to the ground, plus two snow checks
 * per block a new roof covers. No allocation, never per frame or tick.
 */
public final class SnowRoofs {
  private static final Heightmap.Types ROOF = Heightmap.Types.MOTION_BLOCKING_NO_LEAVES;
  private static final Predicate<BlockState> IS_ROOF = ROOF.isOpaque();

  /** Vanilla rebuilds the block right below a change by itself. */
  private static final int FIRST_BELOW = 2;

  /** Reused: block changes only reach the client level on the render thread. */
  private static final BlockPos.MutableBlockPos CURSOR = new BlockPos.MutableBlockPos();

  private SnowRoofs() {}

  /** Called after the client level changed the block at {@code pos}. */
  public static void blockChanged(ClientLevel level, BlockPos pos, BlockState old, BlockState now) {
    if (IS_ROOF.test(old) == IS_ROOF.test(now)) {
      return;
    }
    FestiveLook look = FestiveSeasonsState.look();
    int x = pos.getX();
    int y = pos.getY();
    int z = pos.getZ();
    if (!look.usesSnowyCopies() || level.getHeight(ROOF, x, z) - 1 > y) {
      // No snow, or a higher roof still covers the column: nothing below looks different.
      return;
    }
    BlockState next = level.getBlockState(CURSOR.set(x, y - 1, z));
    // A roof taken away, not a fence or glass that stood on ground with snow.
    boolean uncovers = IS_ROOF.test(old) && (next.isAir() || old.isSolidRender());
    if (uncovers && next.isSolidRender()) {
      return;
    }
    // Water takes the snow at once.
    boolean covers = IS_ROOF.test(now) && now.getFluidState().isEmpty();
    int oldBlocker = Integer.MIN_VALUE;
    int section = Integer.MIN_VALUE;
    for (int below = covers ? y - 1 : y - FIRST_BELOW; below >= level.getMinY(); below--) {
      BlockState state = level.getBlockState(CURSOR.set(x, below, z));
      if (state.isAir()) {
        continue;
      }
      if (uncovers) {
        SnowSettling.uncovered(level, x, below, z);
      } else if (covers) {
        if (oldBlocker == Integer.MIN_VALUE && IS_ROOF.test(state)) {
          oldBlocker = below;
        }
        SnowSettling.covered(level, x, below, z, oldBlocker);
      }
      int here = SectionPos.blockToSectionCoord(below);
      if (here != section) {
        section = here;
        Minecraft.getInstance()
            .levelExtractor
            .setSectionDirty(
                SectionPos.blockToSectionCoord(x), here, SectionPos.blockToSectionCoord(z));
      }
      // The first solid block ends the snow; a log does not (the ground under its tree has snow).
      if (state.isSolidRender() && !state.is(BlockTags.LOGS)) {
        return;
      }
    }
  }
}
