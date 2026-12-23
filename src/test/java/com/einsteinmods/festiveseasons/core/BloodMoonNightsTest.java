package com.einsteinmods.festiveseasons.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class BloodMoonNightsTest {
  private static final int DAY = 24_000;
  private static final int NIGHTS = 4_000;

  @Test
  void aboutOneNightInFourIsRed() {
    int red = 0;
    for (int night = 0; night < NIGHTS; night++) {
      red += BloodMoonNights.isRed(night * (long) DAY + 18_000) ? 1 : 0;
    }
    double share = red / (double) NIGHTS;
    assertTrue(Math.abs(share - 0.25) < 0.03, "share: " + share);
  }

  @Test
  void theMoonKeepsItsColourFromNoonToNoon() {
    for (int night = 0; night < 50; night++) {
      long noon = night * (long) DAY + 6_000;
      boolean red = BloodMoonNights.isRed(noon);
      for (int tick = 0; tick < DAY; tick += 500) {
        assertEquals(red, BloodMoonNights.isRed(noon + tick));
      }
    }
  }
}
