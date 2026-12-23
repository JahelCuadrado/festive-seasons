package com.einsteinmods.festiveseasons.core;

/**
 * The snowy edge along the top of a block's side, shaped and coloured like vanilla's snowy grass
 * side ({@code grass_block_snow.png}): its white pixels are the edge (a few rows with a ragged
 * bottom), copied onto any side texture as ARGB pixels (row by row, {@code size * size}). While the
 * snow grows ({@link SnowCalendar#coverage} under 1) the edge grows down from the top: in each
 * column only the {@code coverage} share of its edge rows shows (rounded up, at least one), and its
 * colour fades in by the same share ({@link SnowCover#mix}), so it matches the block's top and
 * never looks speckled.
 */
public final class SnowEdge {
  /**
   * The side of a texture that lies at the top of a block face. Blocks lying down (a log on its
   * side) turn their side textures a quarter or half turn, so the snowy edge must run along another
   * side of the texture to end up at the top of the face. {@link #turns} is how many clockwise
   * quarter turns bring that side to the top.
   */
  public enum Side {
    TOP(0),
    LEFT(1),
    BOTTOM(2),
    RIGHT(3);

    private final int turns;

    Side(int turns) {
      this.turns = turns;
    }
  }

  private static final int QUARTER_TURNS = 4;

  /** Texture name endings of blocks that can lie down (logs, stems). */
  private static final String[] LYING_SUFFIXES = {"_log", "_log_top", "_stem", "_stem_top"};

  /** Texture name beginnings of blocks that can lie down or face sideways. */
  private static final String[] LYING_PREFIXES = {
    "hay_block",
    "bone_block",
    "basalt_",
    "polished_basalt_",
    "quartz_pillar",
    "purpur_pillar",
    "bamboo_block",
    "stripped_bamboo_block",
    "muddy_mangrove_roots",
    "creaking_heart",
    "barrel_",
    "piston_",
    "observer",
    "crafter_",
    "dispenser_",
    "dropper_",
    "furnace_top"
  };

  /** Whole texture names of blocks that can lie down. */
  private static final String[] LYING_NAMES = {"deepslate", "deepslate_top"};

  /** A pixel of the snowy side counts as snow when this bright... */
  private static final int MIN_LEVEL = 0xB0;

  /** ...and its channels this close together (white or pale blue, not dirt or grass). */
  private static final int MAX_SPREAD = 0x30;

  private SnowEdge() {}

  /**
   * The snow pixels of vanilla's snowy grass side ({@code snowSide}, {@code snowSize} wide) scaled
   * to a {@code size}-wide texture (nearest pixel): each entry is the snow colour, or 0 off the
   * edge.
   */
  public static int[] edge(int[] snowSide, int snowSize, int size) {
    int[] edge = new int[size * size];
    for (int y = 0; y < size; y++) {
      for (int x = 0; x < size; x++) {
        int pixel = snowSide[(y * snowSize / size) * snowSize + x * snowSize / size];
        if (isSnow(pixel)) {
          edge[y * size + x] = pixel | 0xFF000000;
        }
      }
    }
    return edge;
  }

  /**
   * {@code pixels} with the snowy {@code edge} ({@link #edge}, same size) painted over it as far
   * down as it has grown at {@code coverage} and mixed in by that share; clear pixels stay clear.
   */
  public static int[] edged(int[] pixels, int size, int[] edge, float coverage) {
    boolean[] snowy = grown(pixels, size, edge, coverage);
    int[] copy = pixels.clone();
    for (int index = 0; index < copy.length; index++) {
      if (edge[index] != 0 && snowy[index]) {
        copy[index] = SnowCover.mix(pixels[index], edge[index], coverage);
      }
    }
    return copy;
  }

  /**
   * {@link #edged} with the edge along {@code side} of the texture instead of its top, growing
   * inwards from that side.
   */
  public static int[] edgedAlong(int[] pixels, int size, int[] edge, float coverage, Side side) {
    int[] upright = turn(pixels, size, side.turns);
    return turn(edged(upright, size, edge, coverage), size, (QUARTER_TURNS - side.turns) % 4);
  }

  /**
   * True when block texture {@code name} (without folder) belongs to a block that can lie down or
   * face sideways (logs, stems, hay, pillars, basalt, deepslate, barrels, pistons...), so its sides
   * may show the texture turned. Chosen by name, as packs and mods name them alike (user,
   * 2026-12-21: only these get turned copies, to keep the block atlas small).
   */
  public static boolean mayLieDown(String name) {
    for (String suffix : LYING_SUFFIXES) {
      if (name.endsWith(suffix)) {
        return true;
      }
    }
    for (String prefix : LYING_PREFIXES) {
      if (name.startsWith(prefix)) {
        return true;
      }
    }
    for (String whole : LYING_NAMES) {
      if (name.equals(whole)) {
        return true;
      }
    }
    return false;
  }

  /** {@code pixels} turned {@code quarterTurns} quarter turns clockwise. */
  static int[] turn(int[] pixels, int size, int quarterTurns) {
    int[] turned = pixels;
    for (int step = 0; step < quarterTurns; step++) {
      int[] next = new int[turned.length];
      for (int y = 0; y < size; y++) {
        for (int x = 0; x < size; x++) {
          next[y * size + x] = turned[(size - 1 - x) * size + y];
        }
      }
      turned = next;
    }
    return turned;
  }

  /**
   * The opaque edge pixels shown at {@code coverage}: per column, the top {@code coverage} share of
   * the rows down to its lowest edge pixel (rounded up, at least one row while there is any cover).
   */
  static boolean[] grown(int[] pixels, int size, int[] edge, float coverage) {
    boolean[] shown = new boolean[pixels.length];
    if (coverage <= 0.0F) {
      return shown;
    }
    for (int x = 0; x < size; x++) {
      int depth = 0;
      for (int y = 0; y < size; y++) {
        if (edge[y * size + x] != 0) {
          depth = y + 1;
        }
      }
      int rows = Math.min(depth, Math.max(1, (int) Math.ceil(depth * (double) coverage)));
      for (int y = 0; y < rows; y++) {
        int index = y * size + x;
        shown[index] = edge[index] != 0 && pixels[index] >>> 24 != 0;
      }
    }
    return shown;
  }

  private static boolean isSnow(int pixel) {
    if (pixel >>> 24 == 0) {
      return false;
    }
    int red = pixel >> 16 & 0xFF;
    int green = pixel >> 8 & 0xFF;
    int blue = pixel & 0xFF;
    int low = Math.min(red, Math.min(green, blue));
    int high = Math.max(red, Math.max(green, blue));
    return low >= MIN_LEVEL && high - low <= MAX_SPREAD;
  }
}
