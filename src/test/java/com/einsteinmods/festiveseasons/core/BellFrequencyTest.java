package com.einsteinmods.festiveseasons.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class BellFrequencyTest {
  @Test
  void pauseSpansTheBounds() {
    assertEquals(3 * 1200, BellFrequency.NORMAL.pauseTicks(0.0));
    assertTrue(BellFrequency.NORMAL.pauseTicks(0.999_999) < 7 * 1200);
    assertTrue(BellFrequency.OFTEN.pauseTicks(0.5) < BellFrequency.RARE.pauseTicks(0.5));
  }
}
