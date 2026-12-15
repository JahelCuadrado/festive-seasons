package com.einsteinmods.festiveseasons.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import javax.imageio.ImageIO;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * The light sprites drawn by {@code tools/make_textures.py} keep a string unbroken from face to
 * face (and fence to fence): the wire leaves and enters each face at the same height, the bulbs are
 * evenly spaced also across the edge, and the even bulbs light, then the odd ones, so lit and unlit
 * bulbs alternate along the whole string, round corners too.
 */
class LightSpritesTest {
  private static final int SIZE = 16;
  private static final int FRAMES = 8;
  private static final int HALF_CYCLE = FRAMES / 2;

  /** A lit bulb pixel: far brighter than the wire, the unlit glass or anything else drawn. */
  private static final int LIT_BRIGHTNESS = 300;

  @ParameterizedTest
  @ValueSource(strings = {"lights_1", "lights_2", "garland_1", "garland_2"})
  void wireMeetsTheNextFaceAtTheSameHeight(String name) throws IOException {
    BufferedImage image = read(name);
    for (int frame = 0; frame < FRAMES; frame++) {
      int top = frame * SIZE;
      assertEquals(topOpaqueRow(image, 0, top), topOpaqueRow(image, SIZE - 1, top), name);
    }
  }

  @ParameterizedTest
  @ValueSource(strings = {"lights_1", "lights_2", "garland_1", "garland_2"})
  void litBulbsAlternateAlongTheStringAndAcrossTheEdge(String name) throws IOException {
    BufferedImage image = read(name);
    List<Integer> firstFrameLit = litColumns(image, 0);
    List<Integer> laterFrameLit = litColumns(image, HALF_CYCLE);
    assertEquals(2, firstFrameLit.size(), name);
    assertEquals(2, laterFrameLit.size(), name);
    // Lit bulbs 8 px apart within a face and across the edge (one unlit bulb between them).
    int step = firstFrameLit.get(1) - firstFrameLit.get(0);
    assertEquals(step, firstFrameLit.get(0) + SIZE - firstFrameLit.get(1), name);
    // Half a cycle later the other half lights, in between.
    assertEquals(step / 2, Math.abs(laterFrameLit.get(0) - firstFrameLit.get(0)), name);
    for (int frame = 0; frame < FRAMES; frame++) {
      List<Integer> lit = litColumns(image, frame);
      if (frame < HALF_CYCLE) {
        assertEquals(firstFrameLit, lit, name + " frame " + frame);
      } else {
        assertEquals(laterFrameLit, lit, name + " frame " + frame);
        assertNotEquals(firstFrameLit, lit);
      }
    }
  }

  private static BufferedImage read(String name) throws IOException {
    String path = "/assets/festiveseasons/textures/block/" + name + ".png";
    try (InputStream stream = LightSpritesTest.class.getResourceAsStream(path)) {
      assertNotNull(stream, path);
      BufferedImage image = ImageIO.read(stream);
      assertEquals(SIZE * FRAMES, image.getHeight());
      return image;
    }
  }

  private static int topOpaqueRow(BufferedImage image, int x, int top) {
    for (int y = 0; y < SIZE; y++) {
      if ((image.getRGB(x, top + y) >>> 24) != 0) {
        return y;
      }
    }
    return -1;
  }

  /** Leftmost column of each lit bulb in {@code frame}, left to right. */
  private static List<Integer> litColumns(BufferedImage image, int frame) {
    List<Integer> columns = new ArrayList<>();
    for (int x = 0; x < SIZE; x++) {
      boolean lit = false;
      for (int y = 0; y < SIZE; y++) {
        int argb = image.getRGB(x, frame * SIZE + y);
        int brightness = ((argb >> 16) & 0xFF) + ((argb >> 8) & 0xFF) + (argb & 0xFF);
        lit |= (argb >>> 24) != 0 && brightness > LIT_BRIGHTNESS;
      }
      if (lit && (columns.isEmpty() || columns.get(columns.size() - 1) != x - 1)) {
        columns.add(x);
      }
    }
    return columns;
  }
}
