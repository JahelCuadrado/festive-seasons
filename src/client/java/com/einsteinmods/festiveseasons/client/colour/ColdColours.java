package com.einsteinmods.festiveseasons.client.colour;

import com.einsteinmods.festiveseasons.client.FestiveSeasonsState;
import com.einsteinmods.festiveseasons.core.ColdColormap;
import net.minecraft.world.level.FoliageColor;
import net.minecraft.world.level.GrassColor;

/**
 * Keeps the vanilla grass and foliage colormaps of the last resource reload next to their wintry
 * copies, so the cold colours can be switched without reloading resources. Runs on the render
 * thread (resource reload apply, settings screen).
 */
public final class ColdColours {
  private static int[] grass = new int[0];
  private static int[] frostedGrass = grass;
  private static int[] foliage = new int[0];
  private static int[] frostedFoliage = foliage;

  private ColdColours() {}

  /** Called instead of {@code GrassColor.init} by {@code GrassColorReloadListener#apply}. */
  public static void loadGrass(int[] pixels) {
    grass = pixels;
    frostedGrass = ColdColormap.frost(pixels);
    GrassColor.init(FestiveSeasonsState.look().coldColours() ? frostedGrass : grass);
  }

  /** Called instead of {@code FoliageColor.init} by {@code FoliageColorReloadListener#apply}. */
  public static void loadFoliage(int[] pixels) {
    foliage = pixels;
    frostedFoliage = ColdColormap.frost(pixels);
    FoliageColor.init(FestiveSeasonsState.look().coldColours() ? frostedFoliage : foliage);
  }

  /** Switches both colormaps; the caller rebuilds the chunks. */
  public static void select(boolean cold) {
    if (grass.length > 0) {
      GrassColor.init(cold ? frostedGrass : grass);
    }
    if (foliage.length > 0) {
      FoliageColor.init(cold ? frostedFoliage : foliage);
    }
  }
}
