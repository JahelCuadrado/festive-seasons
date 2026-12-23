package com.einsteinmods.festiveseasons.client;

import com.einsteinmods.festiveseasons.config.FestiveSeasonsSettings;
import com.einsteinmods.festiveseasons.core.Holiday;
import com.einsteinmods.festiveseasons.core.SnowStyle;
import org.jspecify.annotations.Nullable;

/**
 * What is shown right now: the settings with today's holiday applied. Immutable, read once per use
 * from {@link FestiveSeasonsState#look()} by meshing threads, renderers and the client tick.
 */
public record FestiveLook(
    boolean snowyLeaves,
    boolean decoratedTrees,
    int treePercent,
    boolean doorWreaths,
    boolean scarves,
    boolean festiveChests,
    boolean coldColours,
    boolean frostedGlass,
    boolean snowGolems,
    boolean santaHats,
    boolean snowyRoofs,
    boolean warmLight,
    boolean santaTrader,
    boolean garlands,
    boolean reindeerGoats,
    boolean christmasSweaters,
    boolean monsterHats,
    boolean horseBells,
    boolean christmasFood,
    boolean poinsettias,
    boolean northernLights,
    boolean santaSleigh,
    boolean christmasMenu,
    boolean tinsel,
    boolean sleighBells,
    SnowStyle snowStyle,
    HalloweenLook halloween) {

  /** No holiday: everything vanilla. */
  public static final FestiveLook VANILLA = vanillaWith(HalloweenLook.OFF);

  /** Every Christmas field off, as in {@link #VANILLA}, with {@code halloween} on top. */
  private static FestiveLook vanillaWith(HalloweenLook halloween) {
    return new FestiveLook(
        false,
        false,
        0,
        false,
        false,
        false,
        false,
        false,
        false,
        false,
        false,
        false,
        false,
        false,
        false,
        false,
        false,
        false,
        false,
        false,
        false,
        false,
        false,
        false,
        false,
        SnowStyle.CAP,
        halloween);
  }

  static FestiveLook of(FestiveSeasonsSettings settings, @Nullable Holiday holiday) {
    if (holiday == Holiday.HALLOWEEN) {
      return vanillaWith(HalloweenLook.of(settings));
    }
    if (holiday != Holiday.CHRISTMAS) {
      return VANILLA;
    }
    return new FestiveLook(
        settings.showsSnowyLeaves(),
        settings.showsDecoratedTrees(),
        settings.treePercent(),
        settings.showsDoorWreaths(),
        settings.showsScarves(),
        settings.showsFestiveChests(),
        settings.showsColdColours(),
        settings.showsFrostedGlass(),
        settings.showsSnowGolems(),
        settings.showsSantaHats(),
        settings.showsSnowyRoofs(),
        settings.showsWarmLight(),
        settings.showsSantaTrader(),
        settings.showsGarlands(),
        settings.showsReindeerGoats(),
        settings.showsChristmasSweaters(),
        settings.showsMonsterHats(),
        settings.showsHorseBells(),
        settings.showsChristmasFood(),
        settings.showsPoinsettias(),
        settings.showsNorthernLights(),
        settings.showsSantaSleigh(),
        settings.showsChristmasMenu(),
        settings.showsTinsel(),
        settings.playsSleighBells(),
        settings.snowStyleOrDefault(),
        HalloweenLook.OFF);
  }

  /**
   * True when this look paints blocks with the snowy texture copies ({@code SnowySpriteSource}),
   * which are only built while it does (user, 2026-12-22: no load time or video memory spent on
   * them outside Christmas).
   */
  public boolean usesSnowyCopies() {
    return snowyRoofs || snowyLeaves;
  }

  /** True when the leaves wrapper adds anything. */
  public boolean dressesLeaves() {
    return snowyLeaves || decoratedTrees || halloween.spookyTrees();
  }

  /** True when chunk meshes built under {@code other} differ from meshes built under this look. */
  boolean meshesDifferFrom(FestiveLook other) {
    return snowyLeaves != other.snowyLeaves
        || (snowyLeaves && snowStyle != other.snowStyle)
        || decoratedTrees != other.decoratedTrees
        || (decoratedTrees && treePercent != other.treePercent)
        || (decoratedTrees && tinsel != other.tinsel)
        || doorWreaths != other.doorWreaths
        || coldColours != other.coldColours
        || frostedGlass != other.frostedGlass
        || snowyRoofs != other.snowyRoofs
        || garlands != other.garlands
        || christmasFood != other.christmasFood
        || poinsettias != other.poinsettias
        || halloween.meshesDifferFrom(other.halloween);
  }
}
