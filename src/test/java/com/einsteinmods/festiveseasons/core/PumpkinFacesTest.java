package com.einsteinmods.festiveseasons.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class PumpkinFacesTest {
  private static final int ROW = 600;

  @Test
  void aPumpkinAlwaysKeepsItsFace() {
    assertEquals(PumpkinFaces.pick(-37, 64, 1_024), PumpkinFaces.pick(-37, 64, 1_024));
  }

  @Test
  void aRowOfPumpkinsShowsEveryFaceInFairShares() {
    int[] seen = new int[PumpkinFaces.OWN_FACES + 1];
    for (int x = 0; x < ROW; x++) {
      int face = PumpkinFaces.pick(x, 70, -5);
      assertTrue(face >= PumpkinFaces.VANILLA_FACE && face <= PumpkinFaces.OWN_FACES);
      seen[face]++;
    }
    int fairShare = ROW / seen.length;
    for (int count : seen) {
      assertTrue(count > fairShare / 2 && count < fairShare * 2, "uneven faces: " + count);
    }
  }
}
