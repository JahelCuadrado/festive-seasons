package com.einsteinmods.festiveseasons.core;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import org.junit.jupiter.api.Test;

class SnowCoverTest {
  private static final int SIZE = 16;
  private static final int WHITE = 0xFFFFFFFF;

  private static int[] texture() {
    int[] pixels = new int[SIZE * SIZE];
    for (int index = 0; index < pixels.length; index++) {
      // A leaf-like texture: every fourth pixel clear, the rest in several shades.
      pixels[index] = index % 4 == 0 ? 0 : 0xFF000000 | (0x30 + (index % 7) * 0x18) * 0x010101;
    }
    return pixels;
  }

  private static int red(int pixel) {
    return pixel >> 16 & 0xFF;
  }

  @Test
  void noCoverKeepsTheTexture() {
    int[] source = texture();
    assertArrayEquals(source, SnowCover.snow(source, 0.0F));
  }

  @Test
  void everyPixelGetsLighterTogetherAsTheCoverGrows() {
    int[] source = texture();
    int[] less = SnowCover.snow(source, 0.3F);
    int[] more = SnowCover.snow(source, 0.7F);
    for (int index = 0; index < source.length; index++) {
      if (source[index] >>> 24 == 0) {
        continue;
      }
      assertTrue(red(less[index]) > red(source[index]), "pixel " + index);
      assertTrue(red(more[index]) > red(less[index]), "pixel " + index);
    }
  }

  @Test
  void clearPixelsStayClearAndAlphaIsKept() {
    int[] source = texture();
    int[] snow = SnowCover.snow(source, 1.0F);
    for (int index = 0; index < source.length; index++) {
      assertEquals(source[index] >>> 24, snow[index] >>> 24, "pixel " + index);
    }
  }

  @Test
  void fullCoverTowardATargetIsTheTarget() {
    int[] grass = new int[SIZE * SIZE];
    Arrays.fill(grass, 0xFF7F7F7F);
    int[] snow = new int[4 * 4];
    Arrays.fill(snow, WHITE);
    assertArrayEquals(
        new int[SIZE * SIZE], subtract(SnowCover.toward(grass, SIZE, snow, 4, 1.0F), WHITE));
  }

  @Test
  void mixIsHalfwayAtHalfCover() {
    assertEquals(0xFF808080, SnowCover.mix(0xFF000000, 0xFFFFFFFF, 0.5F));
  }

  private static int[] subtract(int[] pixels, int value) {
    int[] result = new int[pixels.length];
    for (int index = 0; index < pixels.length; index++) {
      result[index] = pixels[index] - value;
    }
    return result;
  }
}
