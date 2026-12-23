package com.einsteinmods.festiveseasons.config;

import com.einsteinmods.festiveseasons.core.HolidayChoice;
import com.einsteinmods.festiveseasons.core.SnowStyle;
import org.jspecify.annotations.Nullable;

/**
 * On-disk shape of {@code config/festiveseasons.json}. A missing field (Gson reads it as null)
 * takes its default, so a file written by an older version keeps working.
 *
 * @param season which holiday look shows (by the calendar, one all year, or none); default by the
 *     calendar
 * @param snowyLeaves snow on the top of leaves; default on
 * @param decoratedTrees some whole trees get lights; default on
 * @param decoratedTreePercent share of trees decorated, 1-100; default 20
 * @param doorWreaths a wreath on every door; default on
 * @param scarves scarves on iron golems and tamed wolves and cats; default on
 * @param festiveChests Christmas chests in several wrappings; default on
 * @param coldColours wintry grass and foliage colours; default on
 * @param frostedGlass frost along the edges of glass windows and panes; default on
 * @param snowGolems snow golems without their pumpkin, with a carrot nose, hat and scarf; default
 *     on
 * @param santaHats Santa hats on villagers, zombie villagers and wandering traders; default on
 * @param snowyRoofs snow on everything out in the open (ground, block tops, fences, walls, stairs,
 *     slabs) in the Overworld, growing from 1 to 15 December; default on
 * @param warmLight warmer, cosier colour of torch and lantern light; default on
 * @param santaTrader the wandering trader dressed as Santa Claus and its llamas as reindeer;
 *     default on
 * @param garlands strings of twinkling lights along fences and the eaves of stairs; default on
 * @param reindeerGoats goats with antlers, a glowing red nose and a collar with a bell; default on
 * @param christmasSweaters knitted Christmas sweaters on white sheep, villagers and creepers;
 *     default on
 * @param monsterHats Santa hats on zombies and skeletons; default on
 * @param horseBells a collar of jingle bells on horses, donkeys and mules; default on
 * @param christmasFood cookies, pumpkin pies and cakes look like gingerbread men, Christmas
 *     puddings and yule logs; default on
 * @param poinsettias poppies look like red poinsettias; default on
 * @param northernLights soft northern lights in the night sky of cold biomes; default on
 * @param santaSleigh Santa's sleigh crossing the moon on some nights; default on
 * @param christmasMenu festive splash texts and falling snow on the title screen; default on
 * @param tinsel swags of shiny tinsel draped around decorated trees; default off (the lights alone
 *     keep a tree uncluttered)
 * @param snowStyle how the snow on leaves looks; default snowy white leaves
 * @param pumpkinFaces Halloween: carved pumpkins and jack o'lanterns show varied faces; default on
 * @param fenceCobwebs Halloween: a cobweb on some fences; default on
 * @param villagerCostumes Halloween: villagers wear a costume by profession; default on
 * @param mobCostumes Halloween: some monsters and every iron golem wear a pumpkin, some zombies and
 *     skeletons a joke knife; default on
 * @param spookyTrees Halloween: some whole trees get cobwebs (as many as {@code
 *     decoratedTreePercent}); default on
 * @param witchFlight Halloween: a witch on a broom crosses the moon on some nights; default on
 * @param batFlocks Halloween: now and then a flock of bats flies past at night; default on
 * @param nightSpirits Halloween: rarely, a glowing spirit floats by at night; default on
 * @param coffinChests Halloween: plain chests look like coffins; default on
 * @param leafWreaths Halloween: a wreath of dry leaves with a little pumpkin on doors; default on
 * @param petCostumes Halloween: tamed wolves are spiders, tamed cats have bat wings; default on
 * @param bloodMoon Halloween: on some nights the moon is red; default on
 * @param reaperTrader Halloween: the wandering trader is the Grim Reaper; default on
 * @param paperGarlands Halloween: paper bats and pumpkins hang from stair roofs; default on
 * @param watchingEyes Halloween: glowing eyes among the leaves at night; default on
 * @param halloweenMenu Halloween: Halloween splash texts on the title screen; default on
 * @param halloweenSounds Halloween: a wolf howling far off at night, crows by day; default on
 * @param sleighBells sleigh bells far off now and then and while Santa crosses the moon; default on
 */
public record FestiveSeasonsSettings(
    int schemaVersion,
    @Nullable HolidayChoice season,
    @Nullable Boolean snowyLeaves,
    @Nullable Boolean decoratedTrees,
    @Nullable Integer decoratedTreePercent,
    @Nullable Boolean doorWreaths,
    @Nullable Boolean scarves,
    @Nullable Boolean festiveChests,
    @Nullable Boolean coldColours,
    @Nullable Boolean frostedGlass,
    @Nullable Boolean snowGolems,
    @Nullable Boolean santaHats,
    @Nullable Boolean snowyRoofs,
    @Nullable Boolean warmLight,
    @Nullable Boolean santaTrader,
    @Nullable Boolean garlands,
    @Nullable Boolean reindeerGoats,
    @Nullable Boolean christmasSweaters,
    @Nullable Boolean monsterHats,
    @Nullable Boolean horseBells,
    @Nullable Boolean christmasFood,
    @Nullable Boolean poinsettias,
    @Nullable Boolean northernLights,
    @Nullable Boolean santaSleigh,
    @Nullable Boolean christmasMenu,
    @Nullable Boolean tinsel,
    @Nullable SnowStyle snowStyle,
    @Nullable Boolean pumpkinFaces,
    @Nullable Boolean fenceCobwebs,
    @Nullable Boolean villagerCostumes,
    @Nullable Boolean mobCostumes,
    @Nullable Boolean spookyTrees,
    @Nullable Boolean witchFlight,
    @Nullable Boolean batFlocks,
    @Nullable Boolean nightSpirits,
    @Nullable Boolean coffinChests,
    @Nullable Boolean leafWreaths,
    @Nullable Boolean petCostumes,
    @Nullable Boolean bloodMoon,
    @Nullable Boolean reaperTrader,
    @Nullable Boolean paperGarlands,
    @Nullable Boolean watchingEyes,
    @Nullable Boolean halloweenMenu,
    @Nullable Boolean halloweenSounds,
    @Nullable Boolean sleighBells) {
  public static final int CURRENT_SCHEMA_VERSION = 1;
  public static final String FILE_NAME = "festiveseasons.json";
  public static final int MINIMUM_TREE_PERCENT = 1;
  public static final int MAXIMUM_TREE_PERCENT = 100;
  public static final int DEFAULT_TREE_PERCENT = 20;

  public static final FestiveSeasonsSettings DEFAULTS =
      new FestiveSeasonsSettings(
          CURRENT_SCHEMA_VERSION,
          HolidayChoice.AUTOMATIC,
          true,
          true,
          DEFAULT_TREE_PERCENT,
          true,
          true,
          true,
          true,
          true,
          true,
          true,
          true,
          true,
          true,
          true,
          true,
          true,
          true,
          true,
          true,
          true,
          true,
          true,
          true,
          false,
          SnowStyle.SNOWY_LEAVES,
          true,
          true,
          true,
          true,
          true,
          true,
          true,
          true,
          true,
          true,
          true,
          true,
          true,
          true,
          true,
          true,
          true,
          true);

  public HolidayChoice seasonOrDefault() {
    return season == null ? HolidayChoice.AUTOMATIC : season;
  }

  public boolean showsSnowyLeaves() {
    return snowyLeaves == null || snowyLeaves;
  }

  public boolean showsDecoratedTrees() {
    return decoratedTrees == null || decoratedTrees;
  }

  /** Share of decorated trees, clamped to 1-100 (a hand-edited file may hold anything). */
  public int treePercent() {
    return decoratedTreePercent == null
        ? DEFAULT_TREE_PERCENT
        : Math.clamp(decoratedTreePercent, MINIMUM_TREE_PERCENT, MAXIMUM_TREE_PERCENT);
  }

  public boolean showsDoorWreaths() {
    return doorWreaths == null || doorWreaths;
  }

  public boolean showsScarves() {
    return scarves == null || scarves;
  }

  public boolean showsFestiveChests() {
    return festiveChests == null || festiveChests;
  }

  public boolean showsColdColours() {
    return coldColours == null || coldColours;
  }

  public boolean showsFrostedGlass() {
    return frostedGlass == null || frostedGlass;
  }

  public boolean showsSnowGolems() {
    return snowGolems == null || snowGolems;
  }

  public boolean showsSantaHats() {
    return santaHats == null || santaHats;
  }

  public boolean showsSnowyRoofs() {
    return snowyRoofs == null || snowyRoofs;
  }

  public boolean showsWarmLight() {
    return warmLight == null || warmLight;
  }

  public boolean showsSantaTrader() {
    return santaTrader == null || santaTrader;
  }

  public boolean showsGarlands() {
    return garlands == null || garlands;
  }

  public boolean showsReindeerGoats() {
    return reindeerGoats == null || reindeerGoats;
  }

  public boolean showsChristmasSweaters() {
    return christmasSweaters == null || christmasSweaters;
  }

  public boolean showsMonsterHats() {
    return monsterHats == null || monsterHats;
  }

  public boolean showsHorseBells() {
    return horseBells == null || horseBells;
  }

  public boolean showsChristmasFood() {
    return christmasFood == null || christmasFood;
  }

  public boolean showsPoinsettias() {
    return poinsettias == null || poinsettias;
  }

  public boolean showsNorthernLights() {
    return northernLights == null || northernLights;
  }

  public boolean showsSantaSleigh() {
    return santaSleigh == null || santaSleigh;
  }

  public boolean showsChristmasMenu() {
    return christmasMenu == null || christmasMenu;
  }

  public boolean showsTinsel() {
    return tinsel != null && tinsel;
  }

  public SnowStyle snowStyleOrDefault() {
    return snowStyle == null ? SnowStyle.SNOWY_LEAVES : snowStyle;
  }

  public boolean showsPumpkinFaces() {
    return pumpkinFaces == null || pumpkinFaces;
  }

  public boolean showsFenceCobwebs() {
    return fenceCobwebs == null || fenceCobwebs;
  }

  public boolean showsVillagerCostumes() {
    return villagerCostumes == null || villagerCostumes;
  }

  public boolean showsMobCostumes() {
    return mobCostumes == null || mobCostumes;
  }

  public boolean showsSpookyTrees() {
    return spookyTrees == null || spookyTrees;
  }

  public boolean showsWitchFlight() {
    return witchFlight == null || witchFlight;
  }

  public boolean showsBatFlocks() {
    return batFlocks == null || batFlocks;
  }

  public boolean showsNightSpirits() {
    return nightSpirits == null || nightSpirits;
  }

  public boolean showsCoffinChests() {
    return coffinChests == null || coffinChests;
  }

  public boolean showsLeafWreaths() {
    return leafWreaths == null || leafWreaths;
  }

  public boolean showsPetCostumes() {
    return petCostumes == null || petCostumes;
  }

  public boolean showsBloodMoon() {
    return bloodMoon == null || bloodMoon;
  }

  public boolean showsReaperTrader() {
    return reaperTrader == null || reaperTrader;
  }

  public boolean showsPaperGarlands() {
    return paperGarlands == null || paperGarlands;
  }

  public boolean showsWatchingEyes() {
    return watchingEyes == null || watchingEyes;
  }

  public boolean showsHalloweenMenu() {
    return halloweenMenu == null || halloweenMenu;
  }

  public boolean playsHalloweenSounds() {
    return halloweenSounds == null || halloweenSounds;
  }

  public boolean playsSleighBells() {
    return sleighBells == null || sleighBells;
  }
}
