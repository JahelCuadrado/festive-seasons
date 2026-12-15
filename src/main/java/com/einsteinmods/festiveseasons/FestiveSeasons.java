package com.einsteinmods.festiveseasons;

import net.minecraft.resources.Identifier;

/** Mod-wide constants. Festive Seasons is client-only: it has no common entrypoint. */
public final class FestiveSeasons {
  public static final String MOD_ID = "festiveseasons";

  private FestiveSeasons() {}

  public static Identifier id(String path) {
    return Identifier.fromNamespaceAndPath(MOD_ID, path);
  }
}
