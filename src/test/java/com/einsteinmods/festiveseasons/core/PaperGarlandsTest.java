package com.einsteinmods.festiveseasons.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import org.junit.jupiter.api.Test;

class PaperGarlandsTest {
  @Test
  void batsAndPumpkinsTakeTurnsAlongBothAxes() {
    for (int i = -20; i < 20; i++) {
      assertNotEquals(PaperGarlands.layout(i, 7), PaperGarlands.layout(i + 1, 7));
      assertNotEquals(PaperGarlands.layout(-3, i), PaperGarlands.layout(-3, i + 1));
      assertEquals(PaperGarlands.layout(i, 7), PaperGarlands.layout(i + 2, 7));
    }
  }
}
