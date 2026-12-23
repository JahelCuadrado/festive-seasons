package com.einsteinmods.festiveseasons.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.EnumSet;
import org.junit.jupiter.api.Test;

class TreeDecorationsTest {
  private static final int SAMPLE = 20_000;

  @Test
  void decoratedShareFollowsThePercent() {
    int decorated = 0;
    for (int index = 0; index < SAMPLE; index++) {
      if (TreeDecorations.isDecorated(TrunkResolver.packColumn(index * 7, index * -13), 20)) {
        decorated++;
      }
    }
    double share = decorated / (double) SAMPLE;
    assertTrue(share > 0.18 && share < 0.22, "share " + share);
  }

  @Test
  void zeroPercentAndMissingTrunkAreNeverDecorated() {
    assertFalse(TreeDecorations.isDecorated(TrunkResolver.packColumn(1, 2), 0));
    assertFalse(TreeDecorations.isDecorated(TrunkResolver.NO_TRUNK, 100));
    assertTrue(TreeDecorations.isDecorated(TrunkResolver.packColumn(1, 2), 100));
  }

  @Test
  void lightsRingEverySecondRowBetweenTheTinselRows() {
    int startsOnEvenRows = 0;
    for (int index = 0; index < SAMPLE; index++) {
      long trunk = TrunkResolver.packColumn(index * 7, index * -13);
      for (int y = -70; y < -60; y++) {
        assertNotEquals(
            TreeDecorations.hasLights(trunk, y), TreeDecorations.hasLights(trunk, y + 1));
        assertNotEquals(TreeDecorations.hasLights(trunk, y), TreeDecorations.hasTinsel(trunk, y));
        assertEquals(
            TreeDecorations.hasLights(trunk, y), TreeDecorations.hasLights(trunk, y), "stable");
      }
      startsOnEvenRows += TreeDecorations.hasLights(trunk, 64) ? 1 : 0;
    }
    double share = startsOnEvenRows / (double) SAMPLE;
    assertTrue(share > 0.45 && share < 0.55, "share " + share);
  }

  @Test
  void neighbouringBlocksAlongARowTakeTheOtherLightLayout() {
    for (int x = -40; x < 40; x++) {
      for (int z = -40; z < 40; z++) {
        int layout = TreeDecorations.lightLayout(x, z);
        assertTrue(layout >= 1 && layout <= TreeDecorations.LIGHT_LAYOUTS);
        assertNotEquals(layout, TreeDecorations.lightLayout(x + 1, z));
        assertNotEquals(layout, TreeDecorations.lightLayout(x, z + 1));
      }
    }
  }

  @Test
  void tinselHangsOnEverySecondRowFromAStartPickedPerTree() {
    int startsOnEvenRows = 0;
    for (int index = 0; index < SAMPLE; index++) {
      long trunk = TrunkResolver.packColumn(index * 7, index * -13);
      for (int y = -70; y < -60; y++) {
        assertNotEquals(
            TreeDecorations.hasTinsel(trunk, y), TreeDecorations.hasTinsel(trunk, y + 1));
        assertEquals(TreeDecorations.hasTinsel(trunk, y), TreeDecorations.hasTinsel(trunk, y + 2));
      }
      startsOnEvenRows += TreeDecorations.hasTinsel(trunk, 64) ? 1 : 0;
    }
    double share = startsOnEvenRows / (double) SAMPLE;
    assertTrue(share > 0.45 && share < 0.55, "share " + share);
  }

  @Test
  void neighbouringTinselRingsNeverShareAColourAndEveryColourAppears() {
    EnumSet<TinselColour> seen = EnumSet.noneOf(TinselColour.class);
    for (int index = 0; index < SAMPLE; index++) {
      long trunk = TrunkResolver.packColumn(index * 7, index * -13);
      for (int y = -64; y < 320; y += 7) {
        TinselColour colour = TreeDecorations.tinselColour(trunk, y);
        assertNotEquals(colour, TreeDecorations.tinselColour(trunk, y + 2));
        assertEquals(colour, TreeDecorations.tinselColour(trunk, y), "stable");
        seen.add(colour);
      }
    }
    assertEquals(EnumSet.allOf(TinselColour.class), seen);
  }

  @Test
  void aboutOneSideInFiveOfATinselRowShowsACobweb() {
    int webs = 0;
    for (int index = 0; index < SAMPLE; index++) {
      webs += TreeDecorations.hasCobweb(index, 70, -index, 2 + index % 4) ? 1 : 0;
    }
    assertTrue(webs > SAMPLE / 3 && webs < 2 * SAMPLE / 3, "webs: " + webs);
  }

  @Test
  void tinselLayoutsStayInRangeAndAllAppear() {
    int[] layouts = new int[TreeDecorations.TINSEL_LAYOUTS + 1];
    for (int index = 0; index < SAMPLE; index++) {
      layouts[TreeDecorations.tinselLayout(index, 64, -index, 2 + index % 4)]++;
    }
    assertEquals(0, layouts[0]);
    for (int layout = 1; layout <= TreeDecorations.TINSEL_LAYOUTS; layout++) {
      assertTrue(layouts[layout] > SAMPLE / (TreeDecorations.TINSEL_LAYOUTS * 2));
    }
  }
}
