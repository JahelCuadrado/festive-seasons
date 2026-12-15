package com.einsteinmods.festiveseasons.core;

/** How often far-off sleigh bells are heard: a random pause between two bounds, in ticks. */
public enum BellFrequency {
  RARE(8 * BellFrequency.TICKS_PER_MINUTE, 16 * BellFrequency.TICKS_PER_MINUTE),
  NORMAL(3 * BellFrequency.TICKS_PER_MINUTE, 7 * BellFrequency.TICKS_PER_MINUTE),
  OFTEN(1 * BellFrequency.TICKS_PER_MINUTE, 3 * BellFrequency.TICKS_PER_MINUTE);

  static final int TICKS_PER_MINUTE = 20 * 60;

  private final int minimumTicks;
  private final int maximumTicks;

  BellFrequency(int minimumTicks, int maximumTicks) {
    this.minimumTicks = minimumTicks;
    this.maximumTicks = maximumTicks;
  }

  /** Pause before the next bells, for a uniform {@code random} in {@code [0, 1)}. */
  public int pauseTicks(double random) {
    return minimumTicks + (int) (random * (maximumTicks - minimumTicks));
  }
}
