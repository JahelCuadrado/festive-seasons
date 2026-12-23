package com.einsteinmods.festiveseasons.core;

/**
 * Which gaps between fence posts carry a cobweb at Halloween, and which way it hangs. A gap is
 * named by the block on its west (or north) side; both fence blocks around it ask about the same
 * gap, so each draws its half of one web. Depends only on block coordinates, so a web stays put
 * every time its chunk is rebuilt.
 */
public final class FenceCobwebs {
  /** Web sprites: anchored top left, and its mirror anchored top right. */
  public static final int LAYOUTS = 2;

  /** One gap in this many (user, 2026-12-17: twice as many webs as the first 1 in 4). */
  private static final int ONE_IN = 2;

  private static final int WEST_EAST_SALT = 0x0BADC0DE;
  private static final int NORTH_SOUTH_SALT = 0x2C0BEB5D;
  private static final int LAYOUT_SALT = 0x5EB5EB51;

  private FenceCobwebs() {}

  /** True when the gap from {@code x} to {@code x + 1} (a west-east line) carries a web. */
  public static boolean westEast(int x, int y, int z) {
    return Hashing.below(Hashing.mix(x, y, z, WEST_EAST_SALT), ONE_IN) == 0;
  }

  /** True when the gap from {@code z} to {@code z + 1} (a north-south line) carries a web. */
  public static boolean northSouth(int x, int y, int z) {
    return Hashing.below(Hashing.mix(x, y, z, NORTH_SOUTH_SALT), ONE_IN) == 0;
  }

  /**
   * The sprite layout of the web in the gap named by {@code x, y, z}, from 1 to {@link #LAYOUTS}.
   */
  public static int layout(int x, int y, int z) {
    return Hashing.below(Hashing.mix(x, y, z, LAYOUT_SALT), LAYOUTS) + 1;
  }
}
