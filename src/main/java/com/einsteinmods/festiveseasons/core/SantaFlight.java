package com.einsteinmods.festiveseasons.core;

/**
 * When Santa's sleigh crosses the moon, from the day time alone: on about one night in three
 * (picked by a hash of the day number, so every player of a world sees the same nights), for {@link
 * #CROSSING_TICKS} ticks around {@link #MIDDLE_TICK}, while the moon is high in the east.
 */
public final class SantaFlight {
  public static final int TICKS_PER_DAY = 24_000;

  /** About one night in this many is a Santa night. */
  public static final int NIGHTS_PER_FLIGHT = 3;

  /** Twelve seconds at 20 ticks per second. */
  public static final int CROSSING_TICKS = 240;

  /**
   * Mid-crossing: the moon 22.5 degrees short of its highest (vanilla's moon is overhead at 18000),
   * high in the eastern sky, so "up" towards the zenith is clear to anyone facing it.
   */
  public static final int MIDDLE_TICK = 16_500;

  public static final int START_TICK = MIDDLE_TICK - CROSSING_TICKS / 2;

  /** Leg frames in the texture, shown in turn. */
  public static final int LEG_FRAMES = 3;

  public static final int TICKS_PER_LEG_FRAME = 3;

  /** {@link #ticksIntoFlight} outside a crossing. */
  public static final int NOT_FLYING = -1;

  /** Share of the crossing spent fading in at the start and out at the end. */
  private static final float FADE_SHARE = 0.12F;

  private static final int SALT = 0x5A_17A;

  private SantaFlight() {}

  /** Whether the night of day {@code day} (day time / 24000) has a crossing. */
  public static boolean isSantaNight(long day) {
    int hash = Hashing.mix((int) day, (int) (day >>> Integer.SIZE), 0, SALT);
    return Hashing.below(hash, NIGHTS_PER_FLIGHT) == 0;
  }

  /** Whole ticks since this night's crossing began, or {@link #NOT_FLYING}. */
  public static int ticksIntoFlight(long dayTime) {
    int tickOfDay = (int) Math.floorMod(dayTime, (long) TICKS_PER_DAY);
    int ticks = tickOfDay - START_TICK;
    if (ticks < 0 || ticks >= CROSSING_TICKS) {
      return NOT_FLYING;
    }
    return isSantaNight(Math.floorDiv(dayTime, (long) TICKS_PER_DAY)) ? ticks : NOT_FLYING;
  }

  /** Progress through the crossing, 0 to 1, given {@code ticksIntoFlight} and the frame's tick. */
  public static float progress(int ticksIntoFlight, float partialTick) {
    return Math.clamp((ticksIntoFlight + partialTick) / CROSSING_TICKS, 0.0F, 1.0F);
  }

  /** Opacity at {@code progress}: fades in over the first and out over the last 12%. */
  public static float visibility(float progress) {
    return Math.min(1.0F, Math.min(progress, 1.0F - progress) / FADE_SHARE);
  }

  /** Leg frame to show {@code ticksIntoFlight} ticks into the crossing. */
  public static int legFrame(int ticksIntoFlight) {
    return ticksIntoFlight / TICKS_PER_LEG_FRAME % LEG_FRAMES;
  }
}
