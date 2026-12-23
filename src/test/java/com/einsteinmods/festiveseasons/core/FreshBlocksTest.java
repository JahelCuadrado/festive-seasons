package com.einsteinmods.festiveseasons.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class FreshBlocksTest {
  private final FreshBlocks fresh = new FreshBlocks();

  @Test
  void aBlockIsFreshUntilItsTime() {
    fresh.add(0L, 100);
    fresh.add(7L, 200);
    List<Long> settled = new ArrayList<>();
    fresh.settle(99, settled::add);
    assertTrue(settled.isEmpty());
    assertTrue(fresh.contains(0L));
    fresh.settle(100, settled::add);
    assertEquals(List.of(0L), settled);
    assertFalse(fresh.contains(0L));
    assertTrue(fresh.contains(7L));
  }

  @Test
  void addingAgainStartsTheWaitAgain() {
    fresh.add(5L, 100);
    fresh.add(5L, 300);
    assertEquals(1, fresh.count());
    fresh.settle(200, position -> {});
    assertTrue(fresh.contains(5L));
  }

  @Test
  void removedAndClearedBlocksAreForgotten() {
    fresh.add(5L, 100);
    fresh.add(6L, 100);
    fresh.remove(5L);
    fresh.remove(5L);
    assertFalse(fresh.contains(5L));
    assertEquals(1, fresh.count());
    fresh.clear();
    assertFalse(fresh.contains(6L));
    assertEquals(0, fresh.count());
  }

  /** A big floor: packed positions differ by large, regular steps, and must not pile up. */
  @Test
  void aBigFloorFitsUpToTheLimitAndNoFurther() {
    for (int x = 0; x < 64; x++) {
      for (int z = 0; z < 64; z++) {
        fresh.add((long) x << 38 | (long) z << 12 | 64L, 100);
      }
    }
    assertTrue(fresh.count() <= FreshBlocks.MAX_BLOCKS);
    assertTrue(fresh.count() > FreshBlocks.MAX_BLOCKS * 0.98, "count: " + fresh.count());
    fresh.settle(100, position -> {});
    assertEquals(0, fresh.count());
  }
}
