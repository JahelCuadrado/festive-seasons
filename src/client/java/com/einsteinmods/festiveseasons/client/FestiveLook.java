package com.einsteinmods.festiveseasons.client;

import com.einsteinmods.festiveseasons.config.FestiveSeasonsSettings;
import com.einsteinmods.festiveseasons.core.BellFrequency;
import com.einsteinmods.festiveseasons.core.SnowStyle;

/**
 * What is shown right now: the settings with the season applied. Immutable, read once per use from
 * {@link FestiveSeasonsState#look()} by meshing threads, renderers and the client tick.
 */
public record FestiveLook(
    boolean snowyLeaves,
    boolean decoratedTrees,
    int treePercent,
    boolean doorWreaths,
    boolean scarves,
    boolean festiveChests,
    boolean coldColours,
    boolean sleighBells,
    BellFrequency bellFrequency,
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
    boolean musicBox,
    boolean tinsel,
    SnowStyle snowStyle) {

  /** Out of season: everything vanilla. */
  public static final FestiveLook VANILLA =
      new FestiveLook(
          false,
          false,
          0,
          false,
          false,
          false,
          false,
          false,
          BellFrequency.NORMAL,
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
          SnowStyle.CAP);

  static FestiveLook of(FestiveSeasonsSettings settings, boolean inSeason) {
    if (!inSeason) {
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
        settings.playsSleighBells(),
        settings.bellFrequencyOrDefault(),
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
        settings.playsMusicBox(),
        settings.showsTinsel(),
        settings.snowStyleOrDefault());
  }

  /** True when the leaves wrapper adds anything. */
  public boolean dressesLeaves() {
    return snowyLeaves || decoratedTrees;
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
        || poinsettias != other.poinsettias;
  }
}
