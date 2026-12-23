package com.einsteinmods.festiveseasons.core;

/**
 * Where a string of lights runs on one side of a fence, along one of its two lines (west-east or
 * north-south). The string hangs 1/16 in front of the post, inside the block, so an arm crossing
 * that side only interrupts it: the lights stop at the string of the crossing arm and go on past
 * it. So a fence keeps its lights whatever is built next to it (user, 2026-12-22: a fence lost them
 * as soon as another one joined its side).
 */
public final class FenceGarland {
  /** Distance of the string from the block's side: 1/16 in front of the 6-10/16 post. */
  public static final float DEPTH = 5.0F / 16.0F;

  private static final float FAR = 1.0F - DEPTH;
  private static final float MIDDLE = 0.5F;

  private FenceGarland() {}

  /**
   * The pieces of string as pairs {@code from, to} in block units along the line; empty when the
   * line has no arm.
   *
   * @param start the line has its arm towards 0 (west or north)
   * @param end the line has its arm towards 1 (east or south)
   * @param crossing an arm leaves the fence on the side the string hangs on
   * @param behind an arm leaves the fence on the opposite side
   */
  public static float[] pieces(boolean start, boolean end, boolean crossing, boolean behind) {
    if (!start && !end) {
      return new float[0];
    }
    if (crossing) {
      if (start && end) {
        return new float[] {0.0F, DEPTH, FAR, 1.0F};
      }
      return start ? new float[] {0.0F, DEPTH} : new float[] {FAR, 1.0F};
    }
    // On the outside of a corner the string goes on to meet the one round the corner.
    float from = start ? 0.0F : behind ? DEPTH : MIDDLE;
    float to = end ? 1.0F : behind ? FAR : MIDDLE;
    return new float[] {from, to};
  }
}
