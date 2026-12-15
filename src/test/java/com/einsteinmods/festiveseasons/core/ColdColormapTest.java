package com.einsteinmods.festiveseasons.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ColdColormapTest {
  private static final int GRASS_GREEN = 0xFF79C05A;

  @Test
  void greenBecomesBluerPalerAndKeepsAlpha() {
    int frosted = ColdColormap.frostPixel(GRASS_GREEN);
    assertEquals(0xFF, frosted >>> 24);
    int red = (frosted >> 16) & 0xFF;
    int green = (frosted >> 8) & 0xFF;
    int blue = frosted & 0xFF;
    assertTrue(blue > (GRASS_GREEN & 0xFF), "bluer");
    assertTrue(green < ((GRASS_GREEN >> 8) & 0xFF), "less green");
    assertTrue(
        green - red < ((GRASS_GREEN >> 8) & 0xFF) - ((GRASS_GREEN >> 16) & 0xFF), "less saturated");
  }

  @Test
  void blueShiftIsClampedOnWhite() {
    assertEquals(0xFF, ColdColormap.frostPixel(0xFFFFFFFF) & 0xFF);
  }

  @Test
  void inputIsNotChanged() {
    int[] pixels = {GRASS_GREEN};
    int[] frosted = ColdColormap.frost(pixels);
    assertNotSame(pixels, frosted);
    assertEquals(GRASS_GREEN, pixels[0]);
  }
}
