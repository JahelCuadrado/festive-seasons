package com.einsteinmods.festiveseasons.core;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class FenceGarlandTest {
  private static final float NEAR = 5.0F / 16.0F;
  private static final float FAR = 11.0F / 16.0F;

  @Test
  void aStraightFenceHasOneStringAcross() {
    assertArrayEquals(new float[] {0, 1}, FenceGarland.pieces(true, true, false, false));
  }

  @Test
  void theLastFenceOfARowStopsAtItsPost() {
    assertArrayEquals(new float[] {0, 0.5F}, FenceGarland.pieces(true, false, false, false));
    assertArrayEquals(new float[] {0.5F, 1}, FenceGarland.pieces(false, true, false, false));
  }

  @Test
  void aFenceJoiningTheSideOnlyInterruptsTheString() {
    assertArrayEquals(new float[] {0, NEAR, FAR, 1}, FenceGarland.pieces(true, true, true, false));
    assertArrayEquals(new float[] {0, NEAR, FAR, 1}, FenceGarland.pieces(true, true, true, true));
  }

  @Test
  void stringsMeetRoundACorner() {
    // West and north arms: outside (south side) reaches the east side's string, inside stops at it.
    assertArrayEquals(new float[] {0, FAR}, FenceGarland.pieces(true, false, false, true));
    assertArrayEquals(new float[] {0, NEAR}, FenceGarland.pieces(true, false, true, false));
  }

  @Test
  void everyFenceWithAnArmHasLightsOnBothSides() {
    for (int arms = 0; arms < 16; arms++) {
      boolean start = (arms & 1) != 0;
      boolean end = (arms & 2) != 0;
      boolean crossing = (arms & 4) != 0;
      boolean behind = (arms & 8) != 0;
      boolean lit = FenceGarland.pieces(start, end, crossing, behind).length > 0;
      assertTrue(lit == (start || end), "arms " + arms);
    }
  }
}
