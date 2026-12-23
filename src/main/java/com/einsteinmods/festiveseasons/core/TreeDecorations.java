package com.einsteinmods.festiveseasons.core;

/**
 * Which trees are decorated and what each row of their leaves shows. Every answer depends only on
 * block coordinates, so all the leaves of one tree agree and a tree looks the same every time its
 * chunk is rebuilt.
 */
public final class TreeDecorations {
  /**
   * Tinsel sparkle layouts: the strand is the same in all of them (so neighbouring faces join into
   * one swag), only the glints differ and run out of step. {@link #tinselLayout} answers a layout
   * in {@code [1, TINSEL_LAYOUTS]}.
   */
  public static final int TINSEL_LAYOUTS = 2;

  /**
   * Light layouts: the same string, bulbs and timing, only the colours of each pair of bulbs
   * swapped. Neighbouring blocks along a row take turns ({@link #lightLayout}), so both halves of
   * the blink show all the colours: with one layout the even bulbs would always be the same two.
   */
  public static final int LIGHT_LAYOUTS = 2;

  private static final int TREE_SALT = 0x7A3E11C5;
  private static final int TINSEL_ROW_SALT = 0x3A7D5C19;
  private static final int TINSEL_COLOUR_SALT = 0x19E46B2D;
  private static final int TINSEL_STEP_SALT = 0x62B83F05;
  private static final int TINSEL_SPARKLE_SALT = 0x5E0C9A71;
  private static final int COBWEB_SALT = 0x3C0BEB2F;

  /** At Halloween, one open side in this many of a tinsel row shows a cobweb instead. */
  private static final int COBWEB_ONE_IN = 2;

  /**
   * Every second leaf row of a decorated tree carries a swag and the rows between them a ring of
   * lights: one ring per tier, never a blanket.
   */
  private static final int ROW_SPACING = 2;

  private static final TinselColour[] TINSEL_COLOURS = TinselColour.values();
  private static final int PERCENT = 100;

  private TreeDecorations() {}

  /** True when the tree on {@code trunkColumn} is one of the {@code percent} % decorated. */
  public static boolean isDecorated(long trunkColumn, int percent) {
    if (trunkColumn == TrunkResolver.NO_TRUNK || percent <= 0) {
      return false;
    }
    return Hashing.below(treeHash(trunkColumn, TREE_SALT), PERCENT) < percent;
  }

  /**
   * True when the leaves at height {@code y} of the decorated tree on {@code trunkColumn} carry a
   * string of lights on every open side, all at the same height, so the string runs on unbroken
   * from face to face and round the corners: one ring of lights per lit row. Every second row, on
   * the rows the tinsel swags leave free, so lights and tinsel take turns.
   */
  public static boolean hasLights(long trunkColumn, int y) {
    return !hasTinsel(trunkColumn, y);
  }

  /**
   * Light layout in {@code [1, LIGHT_LAYOUTS]} of the leaf, fence or stairs at column {@code x, z}:
   * the next block along any row (one step in x or z) takes the other one; the sides of one block
   * share it, so a string still runs on round its corners.
   */
  public static int lightLayout(int x, int z) {
    return Math.floorMod(x + z, LIGHT_LAYOUTS) + 1;
  }

  /**
   * True when the leaves at height {@code y} of the decorated tree on {@code trunkColumn} carry a
   * tinsel swag on their open sides. Every second row, starting at a height picked per tree, so the
   * swags of one tree line up into rings and neighbouring trees do not all match.
   */
  public static boolean hasTinsel(long trunkColumn, int y) {
    int start = Hashing.below(treeHash(trunkColumn, TINSEL_ROW_SALT), ROW_SPACING);
    return Math.floorMod(y - start, ROW_SPACING) == 0;
  }

  /**
   * Colour of the tinsel swag at height {@code y} of the tree on {@code trunkColumn}: the whole
   * ring is one colour, and the next ring up or down is always another one (each tree walks the
   * colours with its own start and stride).
   */
  public static TinselColour tinselColour(long trunkColumn, int y) {
    int start = Hashing.below(treeHash(trunkColumn, TINSEL_COLOUR_SALT), TINSEL_COLOURS.length);
    int stride =
        1 + Hashing.below(treeHash(trunkColumn, TINSEL_STEP_SALT), TINSEL_COLOURS.length - 1);
    int ring = Math.floorDiv(y, ROW_SPACING);
    return TINSEL_COLOURS[Math.floorMod(start + ring * stride, TINSEL_COLOURS.length)];
  }

  /** Sparkle layout in {@code [1, TINSEL_LAYOUTS]} of the tinsel on one leaf side. */
  public static int tinselLayout(int x, int y, int z, int sideIndex) {
    return Hashing.below(Hashing.mix(x, y, z, TINSEL_SPARKLE_SALT + sideIndex), TINSEL_LAYOUTS) + 1;
  }

  /**
   * At Halloween, true when the open {@code sideIndex} side of the leaf at {@code x, y, z} in a
   * tinsel row ({@link #hasTinsel}) shows a cobweb: a few sides, not a full ring.
   */
  public static boolean hasCobweb(int x, int y, int z, int sideIndex) {
    return Hashing.below(Hashing.mix(x, y, z, COBWEB_SALT + sideIndex), COBWEB_ONE_IN) == 0;
  }

  private static int treeHash(long trunkColumn, int salt) {
    return Hashing.mix(
        TrunkResolver.columnX(trunkColumn), 0, TrunkResolver.columnZ(trunkColumn), salt);
  }
}
