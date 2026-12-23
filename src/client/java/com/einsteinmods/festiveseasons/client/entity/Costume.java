package com.einsteinmods.festiveseasons.client.entity;

import com.einsteinmods.festiveseasons.FestiveSeasons;
import java.util.Locale;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;

/**
 * A Halloween villager costume: clothes drawn in place of the profession clothes ({@code
 * costume/<name>.png} on {@code VillagerModel} UVs) and pieces with volume on the head and body
 * ({@code costume/<name>_extras.png}, shapes in {@link CostumeShapes}). Both textures and the
 * shapes come from {@code COSTUMES} in {@code tools/make_textures.py}; a constant here must have
 * the same name there.
 */
public enum Costume {
  WIZARD,
  PIRATE,
  GHOST,
  PUMPKIN,
  WEREWOLF,
  VAMPIRE,
  SKELETON,
  CREEPER,
  ZOMBIE,
  MUMMY,
  WITCH,
  BAT,
  FRANKENSTEIN,
  BLACK_CAT;

  private final Identifier clothes;
  private final RenderType pieces;

  Costume() {
    String name = name().toLowerCase(Locale.ROOT);
    clothes = FestiveSeasons.id("textures/entity/costume/" + name + ".png");
    pieces =
        RenderTypes.entityCutout(
            FestiveSeasons.id("textures/entity/costume/" + name + "_extras.png"));
  }

  /** The clothes texture, drawn with vanilla's profession-clothes call. */
  public Identifier clothes() {
    return clothes;
  }

  /** Render type of the head and body pieces. */
  RenderType pieces() {
    return pieces;
  }
}
