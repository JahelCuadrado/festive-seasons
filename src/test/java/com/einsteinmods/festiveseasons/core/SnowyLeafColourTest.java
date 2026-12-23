package com.einsteinmods.festiveseasons.core;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class SnowyLeafColourTest {
  private static final double LOW = 40.0;
  private static final double HIGH = 140.0;

  @Test
  void clearPixelsStayClear() {
    assertEquals(0, SnowyLeafColour.snow(0x00FFFFFF, LOW, HIGH));
  }

  @Test
  void keepsAlpha() {
    assertEquals(0x80, SnowyLeafColour.snow(0x80808080, LOW, HIGH) >>> 24);
  }

  @Test
  void brightestPixelIsPureWhite() {
    assertEquals(0xFFFFFFFF, SnowyLeafColour.snow(0xFF8C8C8C, LOW, HIGH));
  }

  @Test
  void darkestPixelTakesTheShadowTone() {
    assertEquals(0xFFC6D6E4, SnowyLeafColour.snow(0xFF282828, LOW, HIGH));
  }

  @Test
  void middleBrightnessTakesAMiddleTone() {
    // 0x5A = 90: (90 - 40) / 100 = 0.5 -> second tone.
    assertEquals(0xFFF1F7FB, SnowyLeafColour.snow(0xFF5A5A5A, LOW, HIGH));
  }
}
