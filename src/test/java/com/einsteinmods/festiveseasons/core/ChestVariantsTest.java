package com.einsteinmods.festiveseasons.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ChestVariantsTest {
  @Test
  void bothHalvesOfADoubleChestMatch() {
    long left = 123_456_789L;
    long right = 123_456_790L;
    assertEquals(ChestVariants.pick(left, right, 4), ChestVariants.pick(right, left, 4));
  }

  @Test
  void everyVariantIsUsed() {
    boolean[] used = new boolean[4];
    for (long position = 0; position < 400; position++) {
      int variant = ChestVariants.pick(position * 4099, position * 4099, used.length);
      assertTrue(variant >= 0 && variant < used.length);
      used[variant] = true;
    }
    for (boolean value : used) {
      assertTrue(value);
    }
  }
}
