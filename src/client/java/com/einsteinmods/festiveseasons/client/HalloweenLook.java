package com.einsteinmods.festiveseasons.client;

import com.einsteinmods.festiveseasons.config.FestiveSeasonsSettings;

/**
 * The Halloween part of a {@link FestiveLook}: all off on every other holiday ({@link #OFF}).
 *
 * @param pumpkinFaces carved pumpkins and jack o'lanterns show varied faces
 * @param fenceCobwebs some fences carry a cobweb
 * @param villagerCostumes villagers wear a costume by profession
 * @param mobCostumes some monsters and every iron golem wear a pumpkin, some zombies and skeletons
 *     a joke knife
 * @param spookyTrees some whole trees get cobwebs (no lights: they read as Christmas)
 * @param treePercent share of trees decorated (the Christmas trees' setting), 1-100
 * @param witchFlight a witch on a broom crosses the moon on some nights
 * @param batFlocks bats fly past at night, a few now and then, sometimes a whole flock
 * @param nightSpirits every few minutes a glowing spirit floats by at night
 * @param coffinChests plain chests look like coffins (trapped, copper and ender ones stay vanilla)
 * @param leafWreaths a wreath of dry leaves on both faces of every door
 * @param petCostumes tamed wolves are spiders, tamed cats have bat wings
 * @param bloodMoon the moon is red on some nights
 * @param reaperTrader the wandering trader is the Grim Reaper, his llamas wear skull masks
 * @param paperGarlands paper bats and pumpkins hang from the edges of stair roofs
 * @param watchingEyes glowing eyes open among the leaves at night
 * @param halloweenMenu Halloween splash texts on the title screen
 * @param sounds a wolf howls far off at night, crows caw by day
 */
public record HalloweenLook(
    boolean pumpkinFaces,
    boolean fenceCobwebs,
    boolean villagerCostumes,
    boolean mobCostumes,
    boolean spookyTrees,
    int treePercent,
    boolean witchFlight,
    boolean batFlocks,
    boolean nightSpirits,
    boolean coffinChests,
    boolean leafWreaths,
    boolean petCostumes,
    boolean bloodMoon,
    boolean reaperTrader,
    boolean paperGarlands,
    boolean watchingEyes,
    boolean halloweenMenu,
    boolean sounds) {
  public static final HalloweenLook OFF =
      new HalloweenLook(
          false, false, false, false, false, 0, false, false, false, false, false, false, false,
          false, false, false, false, false);

  static HalloweenLook of(FestiveSeasonsSettings settings) {
    return new HalloweenLook(
        settings.showsPumpkinFaces(),
        settings.showsFenceCobwebs(),
        settings.showsVillagerCostumes(),
        settings.showsMobCostumes(),
        settings.showsSpookyTrees(),
        settings.treePercent(),
        settings.showsWitchFlight(),
        settings.showsBatFlocks(),
        settings.showsNightSpirits(),
        settings.showsCoffinChests(),
        settings.showsLeafWreaths(),
        settings.showsPetCostumes(),
        settings.showsBloodMoon(),
        settings.showsReaperTrader(),
        settings.showsPaperGarlands(),
        settings.showsWatchingEyes(),
        settings.showsHalloweenMenu(),
        settings.playsHalloweenSounds());
  }

  /** True when chunk meshes built under {@code other} differ from meshes built under this look. */
  boolean meshesDifferFrom(HalloweenLook other) {
    return pumpkinFaces != other.pumpkinFaces
        || fenceCobwebs != other.fenceCobwebs
        || leafWreaths != other.leafWreaths
        || paperGarlands != other.paperGarlands
        || spookyTrees != other.spookyTrees
        || (spookyTrees && treePercent != other.treePercent);
  }
}
