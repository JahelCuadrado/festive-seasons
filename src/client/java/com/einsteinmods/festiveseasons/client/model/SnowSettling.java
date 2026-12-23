package com.einsteinmods.festiveseasons.client.model;

import com.einsteinmods.festiveseasons.client.FestiveSeasonsState;
import com.einsteinmods.festiveseasons.core.FreshBlocks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/**
 * Snow takes a while to settle (user, 2026-12-23): a block just placed outside, or just uncovered
 * by digging or by taking a roof away, stays bare for one to one and a half minutes. Blocks that
 * come with a chunk already have their snow, and so does everything after joining a world again. A
 * block that only changes its state (a door, a gate) keeps its snow, and so does a full block
 * turned into another (grass spreading, a path). A new roof works the other way round: the blocks
 * below keep their snow for as long, then lose it (user, 2026-12-23); water poured on them takes it
 * at once.
 *
 * <p>Cost: per block change, only while the look has snow, two comparisons and the sky check of one
 * block ({@link LevelTreeView#snowReachesGround}); per client tick, one comparison while no block
 * is waiting, else a pass over each table of 4096 in use every {@link #SWEEP_TICKS} ticks; per
 * snowy block of a rebuilt section, one table lookup ({@link FreshBlocks}); so for each one under a
 * roof. Settling rebuilds each section at most once per pass. No allocation.
 */
public final class SnowSettling {
  private static final int WAIT_TICKS = 20 * 60;

  /** Up to this much longer, block by block, so a new floor does not turn white all at once. */
  private static final int EXTRA_TICKS = 20 * 30;

  /** Snow comes in passes: blocks placed one by one do not rebuild their section one by one. */
  private static final int SWEEP_TICKS = 20 * 5;

  /** Outside, still without snow. */
  private static final FreshBlocks FRESH = new FreshBlocks();

  /** Under a new roof, still with snow. */
  private static final FreshBlocks COVERED = new FreshBlocks();

  /** The render thread's, like every block change on the client level. */
  private static final BlockPos.MutableBlockPos CURSOR = new BlockPos.MutableBlockPos();

  private static @Nullable ClientLevel lastLevel;
  private static int now;
  private static int waitTicks = WAIT_TICKS;
  private static int extraTicks = EXTRA_TICKS;
  private static int sweepTicks = SWEEP_TICKS;

  private SnowSettling() {}

  /**
   * True when snow lies on the block at {@code pos}, given whether snow {@code reaches} it now: one
   * just come outside has none yet, one just covered still has it. Any thread.
   */
  static boolean hasSnow(boolean reaches, BlockPos pos) {
    return reaches ? !FRESH.contains(pos.asLong()) : COVERED.contains(pos.asLong());
  }

  /** Called after the client level changed the block at {@code pos}. */
  public static void blockChanged(ClientLevel level, BlockPos pos, BlockState old, BlockState now) {
    if (old.getBlock() == now.getBlock()
        || waitTicks == 0
        || !FestiveSeasonsState.look().usesSnowyCopies()) {
      return;
    }
    if (now.isAir() || now.is(Blocks.MOVING_PISTON) || !now.getFluidState().isEmpty()) {
      FRESH.remove(pos.asLong());
      COVERED.remove(pos.asLong());
      if (!now.getFluidState().isEmpty()) {
        COVERED.remove(BlockPos.asLong(pos.getX(), pos.getY() - 1, pos.getZ()));
      }
      if (old.isSolidRender()) {
        uncovered(level, pos.getX(), pos.getY() - 1, pos.getZ());
      }
    } else if (!old.isSolidRender() || !now.isSolidRender()) {
      COVERED.remove(pos.asLong());
      uncovered(level, pos.getX(), pos.getY(), pos.getZ());
    }
  }

  /** The block at {@code x, y, z} has just come outside: it waits for snow, if snow reaches it. */
  static void uncovered(ClientLevel level, int x, int y, int z) {
    if (waitTicks == 0 || level.getBlockState(CURSOR.set(x, y, z)).isAir()) {
      return;
    }
    if (LevelTreeView.over(level).snowReachesGround(x, y + 1, z)) {
      long position = BlockPos.asLong(x, y, z);
      if (!COVERED.remove(position)) {
        FRESH.add(position, changeTime(position));
      }
    }
  }

  /**
   * A roof has just been built above the block at {@code x, y, z}, whose column's highest block was
   * at {@code oldBlocker}: if it had snow, it keeps it for a while.
   */
  static void covered(ClientLevel level, int x, int y, int z, int oldBlocker) {
    long position = BlockPos.asLong(x, y, z);
    if (waitTicks == 0 || FRESH.contains(position)) {
      return;
    }
    LevelTreeView view = LevelTreeView.over(level);
    if (!view.snowReachesGround(x, y + 1, z)
        && view.snowReachesGround(level, x, y + 1, z, oldBlocker)) {
      COVERED.add(position, changeTime(position));
    }
  }

  private static int changeTime(long position) {
    int extra = extraTicks == 0 ? 0 : Math.floorMod(Long.hashCode(position * 31L), extraTicks);
    return now + waitTicks + extra;
  }

  /** Client tick: the snow comes to, or leaves, the blocks that waited long enough. */
  public static void tick(Minecraft minecraft) {
    if (minecraft.level != lastLevel) {
      lastLevel = minecraft.level;
      FRESH.clear();
      COVERED.clear();
    }
    if (FRESH.count() + COVERED.count() == 0 || minecraft.isPaused()) {
      return;
    }
    if (++now % sweepTicks == 0) {
      FRESH.settle(now, SnowSettling::rebuild);
      COVERED.settle(now, SnowSettling::rebuild);
    }
  }

  private static void rebuild(long position) {
    Minecraft.getInstance()
        .levelExtractor
        .setSectionDirty(
            SectionPos.blockToSectionCoord(BlockPos.getX(position)),
            SectionPos.blockToSectionCoord(BlockPos.getY(position)),
            SectionPos.blockToSectionCoord(BlockPos.getZ(position)));
  }

  /**
   * Test only: how long snow takes to settle or to go; 0 means at once, as in the showcase scenes.
   */
  public static void setWaitForTests(int ticks) {
    waitTicks = ticks;
    extraTicks = 0;
    sweepTicks = 1;
    FRESH.clear();
    COVERED.clear();
  }
}
