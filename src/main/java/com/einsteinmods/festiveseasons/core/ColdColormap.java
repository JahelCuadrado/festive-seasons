package com.einsteinmods.festiveseasons.core;

/**
 * Turns a vanilla biome colormap (grass, foliage) into a wintry one: colours lose some saturation,
 * shift towards blue and lighten a little, as if frosted. Biome differences are kept.
 */
public final class ColdColormap {
  private static final int CHANNEL_MAX = 255;
  private static final float DESATURATE = 0.35F;
  private static final float FROST = 0.14F;
  private static final int BLUE_SHIFT = 16;
  private static final int RED_SHIFT = -6;
  private static final float LUMA_RED = 0.299F;
  private static final float LUMA_GREEN = 0.587F;
  private static final float LUMA_BLUE = 0.114F;

  private ColdColormap() {}

  /** A wintry copy of {@code pixels} (ARGB); the input is not changed. */
  public static int[] frost(int[] pixels) {
    int[] frosted = new int[pixels.length];
    for (int index = 0; index < pixels.length; index++) {
      frosted[index] = frostPixel(pixels[index]);
    }
    return frosted;
  }

  static int frostPixel(int argb) {
    int alpha = argb >>> 24;
    int red = (argb >> 16) & CHANNEL_MAX;
    int green = (argb >> 8) & CHANNEL_MAX;
    int blue = argb & CHANNEL_MAX;
    float luma = LUMA_RED * red + LUMA_GREEN * green + LUMA_BLUE * blue;
    return alpha << 24
        | channel(red, luma, RED_SHIFT) << 16
        | channel(green, luma, 0) << 8
        | channel(blue, luma, BLUE_SHIFT);
  }

  private static int channel(int value, float luma, int shift) {
    float desaturated = value + (luma - value) * DESATURATE + shift;
    float frosted = desaturated + (CHANNEL_MAX - desaturated) * FROST;
    return Math.clamp(Math.round(frosted), 0, CHANNEL_MAX);
  }
}
