package com.einsteinmods.festiveseasons.core;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import org.junit.jupiter.api.Test;

class SnowEdgeTest {
  private static final int SIZE = 4;
  private static final int SNOW = 0xFFF0F4F8;
  private static final int DIRT = 0xFF866043;
  private static final int STONE = 0xFF7F7F7F;

  /** A snowy side: the top row snow, the rest dirt. */
  private static int[] snowySide() {
    int[] side = new int[SIZE * SIZE];
    Arrays.fill(side, DIRT);
    Arrays.fill(side, 0, SIZE, SNOW);
    return side;
  }

  @Test
  void edgeKeepsOnlyTheSnowPixelsScaledToTheTexture() {
    int[] edge = SnowEdge.edge(snowySide(), SIZE, SIZE * 2);
    for (int x = 0; x < SIZE * 2; x++) {
      assertEquals(SNOW, edge[x]);
      assertEquals(SNOW, edge[SIZE * 2 + x]);
      assertEquals(0, edge[2 * SIZE * 2 + x]);
    }
  }

  @Test
  void fullCoverPaintsTheWholeEdgeAndLeavesTheRest() {
    int[] stone = new int[SIZE * SIZE];
    Arrays.fill(stone, STONE);
    int[] edge = SnowEdge.edge(snowySide(), SIZE, SIZE);
    int[] edged = SnowEdge.edged(stone, SIZE, edge, 1.0F);
    for (int index = 0; index < edged.length; index++) {
      assertEquals(index < SIZE ? SNOW : STONE, edged[index]);
    }
  }

  @Test
  void growingCoverGrowsTheEdgeDownAndFadesItsColour() {
    int[] stone = new int[SIZE * SIZE];
    Arrays.fill(stone, STONE);
    int[] side = snowySide();
    Arrays.fill(side, SIZE, 2 * SIZE, SNOW);
    int[] edge = SnowEdge.edge(side, SIZE, SIZE);
    int[] half = SnowEdge.edged(stone, SIZE, edge, 0.5F);
    int halfSnow = SnowCover.mix(STONE, SNOW, 0.5F);
    for (int x = 0; x < SIZE; x++) {
      assertEquals(halfSnow, half[x], "top row, column " + x);
      assertEquals(STONE, half[SIZE + x], "second row, column " + x);
    }
    int[] full = SnowEdge.edged(stone, SIZE, edge, 1.0F);
    assertTrue(Arrays.stream(full, SIZE, 2 * SIZE).allMatch(pixel -> pixel == SNOW));
  }

  @Test
  void edgedAlongPutsTheEdgeOnTheGivenSideOfTheTexture() {
    int[] stone = new int[SIZE * SIZE];
    Arrays.fill(stone, STONE);
    int[] edge = SnowEdge.edge(snowySide(), SIZE, SIZE);
    int[] left = SnowEdge.edgedAlong(stone, SIZE, edge, 1.0F, SnowEdge.Side.LEFT);
    int[] right = SnowEdge.edgedAlong(stone, SIZE, edge, 1.0F, SnowEdge.Side.RIGHT);
    int[] bottom = SnowEdge.edgedAlong(stone, SIZE, edge, 1.0F, SnowEdge.Side.BOTTOM);
    for (int y = 0; y < SIZE; y++) {
      for (int x = 0; x < SIZE; x++) {
        int index = y * SIZE + x;
        assertEquals(x == 0 ? SNOW : STONE, left[index], "left " + x + "," + y);
        assertEquals(x == SIZE - 1 ? SNOW : STONE, right[index], "right " + x + "," + y);
        assertEquals(y == SIZE - 1 ? SNOW : STONE, bottom[index], "bottom " + x + "," + y);
      }
    }
    assertArrayEquals(
        SnowEdge.edged(stone, SIZE, edge, 1.0F),
        SnowEdge.edgedAlong(stone, SIZE, edge, 1.0F, SnowEdge.Side.TOP));
  }

  @Test
  void onlyTexturesOfBlocksThatLieDownGetTurnedEdges() {
    for (String name :
        new String[] {
          "oak_log",
          "stripped_birch_log",
          "crimson_stem",
          "hay_block_side",
          "hay_block_top",
          "bone_block_side",
          "basalt_side",
          "quartz_pillar",
          "purpur_pillar",
          "deepslate",
          "bamboo_block",
          "muddy_mangrove_roots_side",
          "barrel_side",
          "crafter_east",
          "dispenser_front_vertical",
          "furnace_top"
        }) {
      assertTrue(SnowEdge.mayLieDown(name), name);
    }
    for (String name :
        new String[] {"stone", "oak_planks", "deepslate_bricks", "glass", "ochre_froglight_side"}) {
      assertEquals(false, SnowEdge.mayLieDown(name), name);
    }
  }

  @Test
  void clearPixelsStayClear() {
    int[] clear = new int[SIZE * SIZE];
    int[] edge = SnowEdge.edge(snowySide(), SIZE, SIZE);
    assertArrayEquals(clear, SnowEdge.edged(clear, SIZE, edge, 1.0F));
  }
}
