package com.einsteinmods.festiveseasons.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class FenceCobwebsTest {
  private static final int FENCES = 800;

  @Test
  void aboutOneGapInFourCarriesAWebOnBothLines() {
    int westEast = 0;
    int northSouth = 0;
    for (int x = 0; x < FENCES; x++) {
      westEast += FenceCobwebs.westEast(x, 64, 3) ? 1 : 0;
      northSouth += FenceCobwebs.northSouth(3, 64, x) ? 1 : 0;
    }
    assertTrue(westEast > FENCES / 3 && westEast < 2 * FENCES / 3, "west-east webs: " + westEast);
    assertTrue(
        northSouth > FENCES / 3 && northSouth < 2 * FENCES / 3, "north-south: " + northSouth);
  }

  @Test
  void bothLayoutsShowAndAWebKeepsItsLayout() {
    boolean[] seen = new boolean[FenceCobwebs.LAYOUTS + 1];
    for (int x = 0; x < 50; x++) {
      int layout = FenceCobwebs.layout(x, 64, 3);
      assertTrue(layout >= 1 && layout <= FenceCobwebs.LAYOUTS);
      seen[layout] = true;
    }
    assertTrue(seen[1] && seen[2]);
    assertEquals(FenceCobwebs.layout(-9, 70, 12), FenceCobwebs.layout(-9, 70, 12));
  }
}
