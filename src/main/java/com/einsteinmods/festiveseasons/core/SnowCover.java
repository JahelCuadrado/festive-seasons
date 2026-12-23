package com.einsteinmods.festiveseasons.core;

/**
 * Snowy copies of a square texture, as ARGB pixels (row by row, {@code size * size}), for one
 * {@link SnowCalendar#coverage}. Every pixel turns white gradually, all at once: each one is mixed
 * towards its snow colour by the coverage share, so the texture keeps its drawing and slowly fades
 * to snow, with no scattered white pixels (user's choice, 2026-12-21). With full cover the copy is
 * all snow. Alpha is kept, so leaves and plants keep their holes.
 *
 * <p>The snow colour of a pixel is either {@link SnowyLeafColour#snow} (the texture's own light and
 * dark spots in snow tones) or, for ground that turns into plain snow (grass block top), the pixel
 * at the same place of a target texture (vanilla's {@code snow.png}).
 */
public final class SnowCover {
  private static final int CHANNEL = 0xFF;

  private SnowCover() {}

  /** {@code pixels} mixed by {@code coverage} towards snow tones of their own drawing. */
  public static int[] snow(int[] pixels, float coverage) {
    double[] range = luminanceRange(pixels);
    int[] copy = new int[pixels.length];
    for (int index = 0; index < pixels.length; index++) {
      int pixel = pixels[index];
      copy[index] = mix(pixel, SnowyLeafColour.snow(pixel, range[0], range[1]), coverage);
    }
    return copy;
  }

  /**
   * {@code pixels} ({@code size} wide) mixed by {@code coverage} towards {@code target} ({@code
   * targetSize} wide, scaled by nearest pixel), keeping {@code pixels}' alpha.
   */
  public static int[] toward(int[] pixels, int size, int[] target, int targetSize, float coverage) {
    int[] copy = new int[pixels.length];
    for (int y = 0; y < size; y++) {
      for (int x = 0; x < size; x++) {
        int index = y * size + x;
        int goal = target[(y * targetSize / size) * targetSize + x * targetSize / size];
        copy[index] = mix(pixels[index], goal, coverage);
      }
    }
    return copy;
  }

  /**
   * {@code from} mixed towards {@code to} by {@code share} (0 = from, 1 = to), per colour channel;
   * {@code from}'s alpha is kept. A fully clear pixel stays clear.
   */
  public static int mix(int from, int to, float share) {
    int alpha = from >>> 24;
    if (alpha == 0) {
      return 0;
    }
    float t = Math.clamp(share, 0.0F, 1.0F);
    int red = channel(from >> 16, to >> 16, t);
    int green = channel(from >> 8, to >> 8, t);
    int blue = channel(from, to, t);
    return alpha << 24 | red << 16 | green << 8 | blue;
  }

  private static int channel(int from, int to, float t) {
    int start = from & CHANNEL;
    int end = to & CHANNEL;
    return Math.round(start + (end - start) * t);
  }

  /** Lowest and highest {@link SnowyLeafColour#luminance} of the opaque pixels. */
  private static double[] luminanceRange(int[] pixels) {
    double low = Double.MAX_VALUE;
    double high = -Double.MAX_VALUE;
    for (int pixel : pixels) {
      if (pixel >>> 24 != 0) {
        double value = SnowyLeafColour.luminance(pixel);
        low = Math.min(low, value);
        high = Math.max(high, value);
      }
    }
    return new double[] {low, high};
  }
}
