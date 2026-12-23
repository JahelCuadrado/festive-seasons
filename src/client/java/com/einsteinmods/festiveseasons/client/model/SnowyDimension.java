package com.einsteinmods.festiveseasons.client.model;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.level.dimension.DimensionType;

/**
 * Where the mod's snow, frost and far snow belong: a dimension with a sky light and the Overworld's
 * sky ({@code DimensionType#skybox} {@code OVERWORLD}), so the Overworld and modded dimensions that
 * copy it, never the Nether (no sky light) or the End. Sky light alone is not enough: in 26.3 the
 * End's {@code dimension_type/the_end.json} has {@code has_skylight: true} and {@code skybox: end},
 * and the End filled with snow (found 2026-12-22). No allocation, no block or biome read.
 */
public final class SnowyDimension {
  private SnowyDimension() {}

  /** True for a dimension type that gets snow. */
  public static boolean is(DimensionType type) {
    return type.hasSkyLight() && type.skybox() == DimensionType.Skybox.OVERWORLD;
  }

  /** True when the client's current level gets snow; true with no level (models baked early). */
  static boolean current() {
    ClientLevel world = Minecraft.getInstance().level;
    return world == null || is(world.dimensionType());
  }
}
