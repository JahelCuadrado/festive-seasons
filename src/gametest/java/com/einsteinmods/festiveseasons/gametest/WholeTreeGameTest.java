package com.einsteinmods.festiveseasons.gametest;

import com.einsteinmods.festiveseasons.TreeBlocks;
import com.einsteinmods.festiveseasons.core.TreeView;
import com.einsteinmods.festiveseasons.core.TrunkResolver;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.worldgen.features.TreeFeatures;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Real vanilla trees, grown by their world-generation features: the leaves of one tree must all
 * resolve to the same trunk, or a decorated tree would show bare patches. Covers straight, 2x2 and
 * branchy trees; their stored leaf distances are not always exact, which the walk must survive.
 */
public final class WholeTreeGameTest {
  private static final int SPACING = 30;
  private static final int REACH = 12;
  private static final int HEIGHT = 40;
  private static final int PAD = 3;
  private static final int SETTLE_TICKS = 20;
  private static final int MAX_TICKS = 60;
  private static final int TIMING_ROUNDS = 200;
  private static final long NANOS_PER_MICRO = 1_000L;
  private static final Logger LOGGER = LoggerFactory.getLogger(WholeTreeGameTest.class);

  /** Trees grow outside the test's own box, whose edges would stop them. */
  private static final int OUTSIDE = 24;

  private static final long SEED = 263L;

  private static final List<ResourceKey<Feature>> TREES =
      List.of(
          TreeFeatures.OAK,
          TreeFeatures.SPRUCE,
          TreeFeatures.PINE,
          TreeFeatures.BIRCH,
          TreeFeatures.DARK_OAK,
          TreeFeatures.MEGA_SPRUCE,
          TreeFeatures.JUNGLE_TREE_NO_VINE,
          TreeFeatures.FANCY_OAK,
          TreeFeatures.ACACIA,
          TreeFeatures.CHERRY);

  @GameTest(maxTicks = MAX_TICKS)
  public void everyLeafOfATreeFindsTheSameTrunk(GameTestHelper helper) {
    ServerLevel level = helper.getLevel();
    List<BlockPos> origins = new ArrayList<>();
    for (int index = 0; index < TREES.size(); index++) {
      BlockPos origin = helper.absolutePos(new BlockPos(OUTSIDE + index * SPACING, 1, OUTSIDE));
      if (!grow(level, TREES.get(index), origin)) {
        helper.fail("could not grow " + TREES.get(index).identifier());
        return;
      }
      origins.add(origin);
    }
    // Leaf distances settle through scheduled block ticks, as after any world change in game.
    helper.runAfterDelay(SETTLE_TICKS, () -> check(helper, level, origins));
  }

  private static void check(GameTestHelper helper, ServerLevel level, List<BlockPos> origins) {
    TreeView view =
        (x, y, z) -> TreeBlocks.treeDistance(level.getBlockState(new BlockPos(x, y, z)));
    StringBuilder report = new StringBuilder();
    boolean allGood = true;
    for (int index = 0; index < TREES.size(); index++) {
      ResourceKey<Feature> tree = TREES.get(index);
      BlockPos origin = origins.get(index);
      Map<Long, Integer> trunks = new HashMap<>();
      int leaves = 0;
      for (BlockPos pos :
          BlockPos.betweenClosed(
              origin.offset(-REACH, 0, -REACH), origin.offset(REACH, HEIGHT, REACH))) {
        BlockState state = level.getBlockState(pos);
        if (!state.hasProperty(LeavesBlock.DISTANCE)
            || state.getValue(LeavesBlock.PERSISTENT)
            || state.getValue(LeavesBlock.DISTANCE) >= LeavesBlock.DECAY_DISTANCE) {
          continue;
        }
        long trunk =
            TrunkResolver.resolve(
                view, pos.getX(), pos.getY(), pos.getZ(), state.getValue(LeavesBlock.DISTANCE));
        trunks.merge(trunk, 1, Integer::sum);
        leaves++;
      }
      int largest = trunks.values().stream().mapToInt(Integer::intValue).max().orElse(0);
      report.append(
          String.format(
              "%s %d of %d %s; ",
              tree.identifier().getPath(), largest, leaves, describe(trunks, origin)));
      if (leaves == 0 || largest != leaves) {
        allGood = false;
      }
    }
    LOGGER.info("Whole trees: {}", report);
    helper.assertTrue(allGood, "trees split across trunks: " + report);
    measure(level, origins);
    helper.succeed();
  }

  /**
   * Dev-only timing (logged, not asserted): nanoseconds per leaf to resolve its trunk, through a
   * reused cursor as the meshing view does. Server block reads are slower than a meshing region's
   * array reads, so this is an upper bound.
   */
  private static void measure(ServerLevel level, List<BlockPos> origins) {
    BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
    TreeView view = (x, y, z) -> TreeBlocks.treeDistance(level.getBlockState(cursor.set(x, y, z)));
    List<long[]> leaves = new ArrayList<>();
    int total = 0;
    for (BlockPos origin : origins) {
      for (BlockPos pos :
          BlockPos.betweenClosed(
              origin.offset(-REACH, 0, -REACH), origin.offset(REACH, HEIGHT, REACH))) {
        BlockState state = level.getBlockState(pos);
        if (state.hasProperty(LeavesBlock.DISTANCE)
            && !state.getValue(LeavesBlock.PERSISTENT)
            && state.getValue(LeavesBlock.DISTANCE) < LeavesBlock.DECAY_DISTANCE) {
          total++;
          if (showsAnOrnament(level, pos)) {
            leaves.add(
                new long[] {
                  pos.getX(), pos.getY(), pos.getZ(), state.getValue(LeavesBlock.DISTANCE)
                });
          }
        }
      }
    }
    long sink = 0;
    long best = Long.MAX_VALUE;
    for (int round = 0; round < TIMING_ROUNDS; round++) {
      long start = System.nanoTime();
      for (long[] leaf : leaves) {
        sink +=
            TrunkResolver.resolve(view, (int) leaf[0], (int) leaf[1], (int) leaf[2], (int) leaf[3]);
      }
      best = Math.min(best, System.nanoTime() - start);
    }
    LOGGER.info(
        "Trunk walk: {} of {} leaves walk, best round {} us, {} ns per walked leaf (checksum {})",
        leaves.size(),
        total,
        best / NANOS_PER_MICRO,
        best / Math.max(1, leaves.size()),
        sink);
  }

  /**
   * Same rule as the client's leaves model: any horizontal side open to air walks, since a row of
   * lights or tinsel is only known once the trunk is.
   */
  private static boolean showsAnOrnament(ServerLevel level, BlockPos pos) {
    for (Direction side : Direction.Plane.HORIZONTAL) {
      if (level.getBlockState(pos.relative(side)).isAir()) {
        return true;
      }
    }
    return false;
  }

  private static String describe(Map<Long, Integer> trunks, BlockPos origin) {
    StringBuilder text = new StringBuilder("[");
    trunks.forEach(
        (trunk, count) ->
            text.append(
                    trunk == TrunkResolver.NO_TRUNK
                        ? "none"
                        : (TrunkResolver.columnX(trunk) - origin.getX())
                            + ","
                            + (TrunkResolver.columnZ(trunk) - origin.getZ()))
                .append("=")
                .append(count)
                .append(" "));
    return text.append("]").toString();
  }

  private static boolean grow(ServerLevel level, ResourceKey<Feature> feature, BlockPos origin) {
    for (BlockPos pos :
        BlockPos.betweenClosed(origin.offset(-PAD, -1, -PAD), origin.offset(PAD, -1, PAD))) {
      level.setBlockAndUpdate(pos, Blocks.DIRT.defaultBlockState());
    }
    return level
        .registryAccess()
        .lookupOrThrow(Registries.FEATURE)
        .getOrThrow(feature)
        .value()
        .place(level, level.getChunkSource().getGenerator(), RandomSource.create(SEED), origin);
  }
}
