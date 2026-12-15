package com.einsteinmods.festiveseasons.core;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

class TrunkResolverTest {
  /** A tiny world of logs and leaves; leaf distances are computed as vanilla's decay does. */
  private static final class FakeTree implements TreeView {
    private final Map<Long, Integer> blocks = new HashMap<>();

    FakeTree log(int x, int y, int z) {
      blocks.put(key(x, y, z), LOG);
      return this;
    }

    FakeTree leaf(int x, int y, int z, int distance) {
      blocks.put(key(x, y, z), distance);
      return this;
    }

    @Override
    public int treeDistance(int x, int y, int z) {
      return blocks.getOrDefault(key(x, y, z), NOT_TREE);
    }

    private static long key(int x, int y, int z) {
      return ((long) x & 0x1FFFFF) << 42 | ((long) y & 0x1FFFFF) << 21 | ((long) z & 0x1FFFFF);
    }
  }

  @Test
  void straightTrunkLeavesAllResolveToTheTrunkColumn() {
    FakeTree tree = new FakeTree();
    for (int y = 0; y < 8; y++) {
      tree.log(10, y, 20);
    }
    tree.leaf(11, 6, 20, 1).leaf(12, 6, 20, 2).leaf(12, 7, 20, 3).leaf(10, 8, 20, 1);
    long trunk = TrunkResolver.packColumn(10, 20);
    assertEquals(trunk, TrunkResolver.resolve(tree, 11, 6, 20, 1));
    assertEquals(trunk, TrunkResolver.resolve(tree, 12, 6, 20, 2));
    assertEquals(trunk, TrunkResolver.resolve(tree, 12, 7, 20, 3));
    assertEquals(trunk, TrunkResolver.resolve(tree, 10, 8, 20, 1));
  }

  @Test
  void diagonalBranchLeadsBackToTheTrunk() {
    FakeTree tree = new FakeTree();
    for (int y = 0; y < 5; y++) {
      tree.log(0, y, 0);
    }
    // Acacia-like branch going up and out diagonally.
    tree.log(1, 5, 0).log(2, 6, 0).log(3, 7, 0);
    tree.leaf(3, 8, 0, 1);
    assertEquals(TrunkResolver.packColumn(0, 0), TrunkResolver.resolve(tree, 3, 8, 0, 1));
  }

  @Test
  void twoByTwoTrunkCountsAsItsNorthWestColumn() {
    FakeTree tree = new FakeTree();
    for (int y = 0; y < 6; y++) {
      tree.log(4, y, 4).log(5, y, 4).log(4, y, 5).log(5, y, 5);
    }
    tree.leaf(6, 5, 5, 1).leaf(3, 5, 4, 1);
    long trunk = TrunkResolver.packColumn(4, 4);
    assertEquals(trunk, TrunkResolver.resolve(tree, 6, 5, 5, 1));
    assertEquals(trunk, TrunkResolver.resolve(tree, 3, 5, 4, 1));
  }

  @Test
  void staleDistancesStillLeadToTheTrunk() {
    FakeTree tree = new FakeTree();
    for (int y = 0; y < 6; y++) {
      tree.log(0, y, 0);
    }
    // Seen in grown trees: a leaf keeps distance 3 next to a leaf of distance 1.
    tree.leaf(1, 5, 0, 1).leaf(2, 5, 0, 3).leaf(2, 6, 0, 3);
    assertEquals(TrunkResolver.packColumn(0, 0), TrunkResolver.resolve(tree, 2, 5, 0, 3));
    assertEquals(TrunkResolver.packColumn(0, 0), TrunkResolver.resolve(tree, 2, 6, 0, 3));
  }

  @Test
  void leavesWithoutAWayToALogHaveNoTrunk() {
    FakeTree tree = new FakeTree().leaf(0, 0, 0, 3);
    assertEquals(TrunkResolver.NO_TRUNK, TrunkResolver.resolve(tree, 0, 0, 0, 3));
  }

  @Test
  void walkNeverLeavesOneSectionAroundTheLeaf() {
    FakeTree tree = new FakeTree();
    for (int y = -40; y < 0; y++) {
      tree.log(0, y, 0);
    }
    tree.leaf(0, 0, 0, 1);
    // Strict views throw beyond 15 blocks, as RenderSectionRegion would.
    TreeView strict =
        (x, y, z) -> {
          if (Math.abs(x) > TrunkResolver.MAX_STEPS
              || Math.abs(y) > TrunkResolver.MAX_STEPS
              || Math.abs(z) > TrunkResolver.MAX_STEPS) {
            throw new IndexOutOfBoundsException("outside the meshing region");
          }
          return tree.treeDistance(x, y, z);
        };
    assertEquals(TrunkResolver.packColumn(0, 0), TrunkResolver.resolve(strict, 0, 0, 0, 1));
  }
}
