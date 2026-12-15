package com.einsteinmods.festiveseasons.client.menu;

import com.einsteinmods.festiveseasons.client.FestiveSeasonsState;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.RandomSource;
import net.minecraft.util.Util;

/**
 * Gently falling snow over the title screen panorama. Each flake's place is a pure function of the
 * clock and its fixed seeds (no state, no per-frame objects in this class): per frame, one volatile
 * read and {@value #FLAKES} small rectangles, each a vanilla GUI fill.
 */
public final class TitleSnow {
  private static final int FLAKES = 90;
  private static final float MILLIS_PER_SECOND = 1000.0F;
  private static final float MIN_FALL_SPEED = 10.0F;
  private static final float FALL_SPEED_SPREAD = 18.0F;
  private static final float SWAY_PIXELS = 7.0F;
  private static final float MIN_SWAY_SPEED = 0.4F;
  private static final float SWAY_SPEED_SPREAD = 0.6F;
  private static final int BIG_FLAKE_EVERY = 4;
  private static final int SMALL_FLAKE = 1;
  private static final int BIG_FLAKE = 2;
  private static final int MIN_ALPHA = 0x70;
  private static final int ALPHA_SPREAD = 0x70;
  private static final int WHITE = 0xFFFFFF;
  private static final long SEED = 1225L;

  private static final float[] START_X = new float[FLAKES];
  private static final float[] START_Y = new float[FLAKES];
  private static final float[] FALL_SPEED = new float[FLAKES];
  private static final float[] SWAY_SPEED = new float[FLAKES];
  private static final float[] SWAY_PHASE = new float[FLAKES];
  private static final int[] COLOUR = new int[FLAKES];

  static {
    RandomSource random = RandomSource.create(SEED);
    for (int flake = 0; flake < FLAKES; flake++) {
      START_X[flake] = random.nextFloat();
      START_Y[flake] = random.nextFloat();
      FALL_SPEED[flake] = MIN_FALL_SPEED + random.nextFloat() * FALL_SPEED_SPREAD;
      SWAY_SPEED[flake] = MIN_SWAY_SPEED + random.nextFloat() * SWAY_SPEED_SPREAD;
      SWAY_PHASE[flake] = random.nextFloat() * (float) (Math.PI * 2);
      int alpha = MIN_ALPHA + random.nextInt(ALPHA_SPREAD);
      COLOUR[flake] = alpha << 24 | WHITE;
    }
  }

  private TitleSnow() {}

  public static void extract(GuiGraphicsExtractor graphics) {
    if (!FestiveSeasonsState.look().christmasMenu()) {
      return;
    }
    int width = graphics.guiWidth();
    int height = graphics.guiHeight();
    float seconds = (Util.getMillis() % (1000L * 60 * 60)) / MILLIS_PER_SECOND;
    for (int flake = 0; flake < FLAKES; flake++) {
      int size = flake % BIG_FLAKE_EVERY == 0 ? BIG_FLAKE : SMALL_FLAKE;
      float fallen = START_Y[flake] * height + seconds * FALL_SPEED[flake];
      int y = (int) (fallen % (height + size)) - size;
      float sway = (float) Math.sin(seconds * SWAY_SPEED[flake] + SWAY_PHASE[flake]) * SWAY_PIXELS;
      int x = Math.floorMod((int) (START_X[flake] * width + sway), width);
      graphics.fill(x, y, x + size, y + size, COLOUR[flake]);
    }
  }
}
