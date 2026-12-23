package com.einsteinmods.festiveseasons.core;

/** What hangs from each eave block: a paper bat and a paper pumpkin by turns, one a block. */
public final class PaperGarlands {
  /** Sprites: 1 a paper bat, 2 a paper pumpkin. */
  public static final int LAYOUTS = 2;

  private PaperGarlands() {}

  /** The sprite layout at that block, from 1 to {@link #LAYOUTS}. Allocation-free. */
  public static int layout(int x, int z) {
    return 1 + ((x + z) & 1);
  }
}
