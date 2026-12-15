package com.einsteinmods.festiveseasons.core;

/**
 * Finds which tree a leaf belongs to, so a whole tree can be decorated the same way. From the leaf
 * it walks through the leaves towards smaller decay distances until it reaches a log, then follows
 * the logs down (and along branches) towards the trunk, and returns the column it ends on.
 * Allocation-free.
 *
 * <p>Stored leaf distances are not always exact: vanilla only recomputes them when a neighbour
 * changes, so a grown tree can hold leaves whose distance is too high or too low. The walk
 * therefore steps to the closest neighbour, and crosses flat stretches (same distance) without
 * stepping straight back.
 *
 * <p>The walk is limited to {@link #MAX_STEPS} blocks in total: chunk meshing reads blocks through
 * a {@code RenderSectionRegion}, which only holds the section being built plus one section (16
 * blocks) around it, and reading further throws.
 */
public final class TrunkResolver {
  /** Returned when the leaf reaches no log (player-placed leaves, broken trees). */
  public static final long NO_TRUNK = Long.MIN_VALUE;

  /** Total blocks walked, leaves plus logs; with the final probes it stays within 16 blocks. */
  public static final int MAX_STEPS = 15;

  private static final int NONE = -1;
  private static final int[] SIDE_X = {0, 0, 0, 0, -1, 1};
  private static final int[] SIDE_Y = {-1, 1, 0, 0, 0, 0};
  private static final int[] SIDE_Z = {0, 0, -1, 1, 0, 0};
  private static final int[] DOWN_X = {0, -1, 1, 0, 0, -1, -1, 1, 1};
  private static final int[] DOWN_Z = {0, 0, 0, -1, 1, -1, 1, -1, 1};

  /** Sideways steps along a branch, in opposite pairs (straight, then diagonal). */
  private static final int[] ACROSS_X = {-1, 1, 0, 0, -1, 1, -1, 1};

  private static final int[] ACROSS_Z = {0, 0, -1, 1, -1, 1, 1, -1};

  private TrunkResolver() {}

  /**
   * The packed trunk column ({@link #packColumn}) of the tree holding the leaf at {@code x, y, z}
   * with decay {@code distance}, or {@link #NO_TRUNK}.
   */
  public static long resolve(TreeView view, int x, int y, int z, int distance) {
    int steps = 0;
    int currentDistance = distance;
    int cameFrom = NONE;
    while (currentDistance > TreeView.LOG) {
      if (steps == MAX_STEPS) {
        return NO_TRUNK;
      }
      int closerSide = NONE;
      int closerDistance = currentDistance;
      int flatSide = NONE;
      for (int side = 0; side < SIDE_X.length; side++) {
        int neighbour = view.treeDistance(x + SIDE_X[side], y + SIDE_Y[side], z + SIDE_Z[side]);
        if (neighbour < TreeView.LOG) {
          continue;
        }
        if (neighbour < closerDistance) {
          closerDistance = neighbour;
          closerSide = side;
        } else if (neighbour == currentDistance && flatSide == NONE && side != cameFrom) {
          flatSide = side;
        }
      }
      int side = closerSide != NONE ? closerSide : flatSide;
      if (side == NONE) {
        return NO_TRUNK;
      }
      x += SIDE_X[side];
      y += SIDE_Y[side];
      z += SIDE_Z[side];
      currentDistance = closerSide != NONE ? closerDistance : currentDistance;
      cameFrom = opposite(side);
      steps++;
    }
    int cameAcross = NONE;
    while (steps < MAX_STEPS) {
      int below = 0;
      while (below < DOWN_X.length
          && view.treeDistance(x + DOWN_X[below], y - 1, z + DOWN_Z[below]) != TreeView.LOG) {
        below++;
      }
      if (below < DOWN_X.length) {
        x += DOWN_X[below];
        y--;
        z += DOWN_Z[below];
        cameAcross = NONE;
        steps++;
        continue;
      }
      // A sideways branch (fancy oak, cherry): follow it back along its logs.
      int across = 0;
      while (across < ACROSS_X.length
          && (across == cameAcross
              || view.treeDistance(x + ACROSS_X[across], y, z + ACROSS_Z[across])
                  != TreeView.LOG)) {
        across++;
      }
      if (across == ACROSS_X.length) {
        break;
      }
      x += ACROSS_X[across];
      z += ACROSS_Z[across];
      cameAcross = opposite(across);
      steps++;
    }
    // A 2x2 trunk (dark oak, big spruce, big jungle) counts as its north-west column.
    if (view.treeDistance(x - 1, y, z) == TreeView.LOG) {
      x--;
    }
    if (view.treeDistance(x, y, z - 1) == TreeView.LOG) {
      z--;
    }
    return packColumn(x, z);
  }

  /** Sides and sideways steps are listed in opposite pairs. */
  private static int opposite(int side) {
    return side ^ 1;
  }

  public static long packColumn(int x, int z) {
    return ((long) x << 32) | (z & 0xFFFFFFFFL);
  }

  public static int columnX(long column) {
    return (int) (column >> 32);
  }

  public static int columnZ(long column) {
    return (int) column;
  }
}
