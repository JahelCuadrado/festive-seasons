package com.einsteinmods.festiveseasons.core;

/**
 * Read-only view of the blocks around a leaf, in the terms vanilla's leaf decay uses ({@code
 * LeavesBlock#getOptionalDistanceAt}): a log is distance 0, a leaf its {@code distance} property.
 */
@FunctionalInterface
public interface TreeView {
  /** Returned for a log ({@code minecraft:logs}). */
  int LOG = 0;

  /** Returned for anything that is neither a log nor a non-persistent leaf. */
  int NOT_TREE = -1;

  /** {@link #LOG}, a leaf's distance (1-7), or {@link #NOT_TREE}. */
  int treeDistance(int x, int y, int z);
}
