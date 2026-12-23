package com.einsteinmods.festiveseasons.core;

/**
 * Turns a texture's pixels into snow, keeping their shape: every pixel keeps its alpha and takes
 * one of four snow tones by its brightness within the texture, so the snowy copy keeps the
 * texture's light and dark spots ({@link SnowCover}).
 */
public final class SnowyLeafColour {
  /** Snow tones, brightest first (RGB). */
  private static final int[] RAMP = {0xFFFFFF, 0xF1F7FB, 0xDEEAF2, 0xC6D6E4};

  /** Brightness fractions above which a pixel takes RAMP[0], RAMP[1], RAMP[2]. */
  private static final double[] THRESHOLDS = {0.66, 0.4, 0.18};

  private SnowyLeafColour() {}

  /** Perceived brightness of an ARGB colour, 0 to 255 (ITU-R BT.601 weights). */
  public static double luminance(int argb) {
    return 0.299 * ((argb >> 16) & 0xFF) + 0.587 * ((argb >> 8) & 0xFF) + 0.114 * (argb & 0xFF);
  }

  /**
   * The snow colour (ARGB) for {@code argb}, whose texture's opaque pixels range from {@code low}
   * to {@code high} in {@link #luminance}. A fully clear pixel stays clear.
   */
  public static int snow(int argb, double low, double high) {
    int alpha = argb >>> 24;
    if (alpha == 0) {
      return 0;
    }
    double value = (luminance(argb) - low) / Math.max(1.0, high - low);
    int tone = RAMP.length - 1;
    for (int index = 0; index < THRESHOLDS.length; index++) {
      if (value > THRESHOLDS[index]) {
        tone = index;
        break;
      }
    }
    return (alpha << 24) | RAMP[tone];
  }
}
