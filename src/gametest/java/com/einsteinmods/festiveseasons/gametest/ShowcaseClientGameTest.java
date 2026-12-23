package com.einsteinmods.festiveseasons.gametest;

import com.einsteinmods.festiveseasons.client.FestiveSeasonsState;
import com.einsteinmods.festiveseasons.client.config.FestiveSeasonsSettingsScreen;
import com.einsteinmods.festiveseasons.client.model.SnowSettling;
import com.einsteinmods.festiveseasons.client.night.HalloweenNight;
import com.einsteinmods.festiveseasons.config.FestiveSeasonsSettings;
import com.einsteinmods.festiveseasons.core.HolidayChoice;
import com.einsteinmods.festiveseasons.core.SantaFlight;
import com.einsteinmods.festiveseasons.core.SnowStyle;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.phys.AABB;

/**
 * Dev-only showcase: a small superflat scene with trees, doors, chests, an iron golem and a tamed
 * wolf and cat, every tree decorated, plus (east of it) glass windows and panes, fences, walls,
 * stairs and slabs, a snow golem, villagers, a zombie villager, a wandering trader dressed as Santa
 * and his two llamas as reindeer, lit by torches and lanterns, and (further east) a yard with a
 * fence line, a small stairs roof, lanterns and a bell, and (beyond it, x 60-88) reindeer goats,
 * sheep, villagers and creepers in sweaters, hatted zombies and skeletons, and horses, a donkey and
 * a mule with bells, and (x 92-103) Christmas food and poinsettias (placed, potted, in item frames
 * and held by an iron golem); shot by day and by night plus close-ups, then the northern lights in
 * a snowy patch at x 112-127, after a first shot of the Christmas title screen (vanilla panorama,
 * falling snow, festive splash), Santa's sleigh crossing a full moon, and a roofed hut at x
 * -32..-24 with the same stairs, fence, slab and leaves inside and outside (snow only outside); the
 * trees are shot in both snow styles. Saved in {@code build/run/clientGameTest/screenshots}.
 */
public final class ShowcaseClientGameTest implements FabricClientGameTest {
  private static final int IMAGE_WIDTH = 1280;
  private static final int IMAGE_HEIGHT = 720;
  private static final int SHOWCASE_RENDER_DISTANCE = 6;
  private static final int SETTLE_TICKS = 80;
  private static final int SHORT_SETTLE_TICKS = 30;
  static final int GROUND = -60;
  private static final int ALL_TREES = 100;
  private static final int LIGHT_HALF_CYCLE_TICKS = 20;
  private static final float FACING_NORTH = 180.0F;
  private static final AABB MENAGERIE = new AABB(58, -64, 0, 90, -50, 24);

  /** One villager per Halloween costume, x 162-189 (clear of the fences, which end at x 159). */
  private static final AABB PARADE = new AABB(160, -64, 0, 192, -50, 14);

  /** Every vanilla profession but none, in the order of the parade (x 162.5, 164.5, ...). */
  private static final String[] PARADE_PROFESSIONS = {
    "librarian", "cartographer", "cleric", "farmer", "shepherd", "butcher", "armorer",
    "weaponsmith", "toolsmith", "mason", "fisherman", "fletcher", "leatherworker", "nitwit"
  };

  private static final double PARADE_FIRST_X = 162.5;
  private static final double PARADE_STEP = 2.0;
  private static final int PARADE_GROUP = 4;

  private static final AABB PANTRY = new AABB(90, -64, -2, 106, -50, 8);
  private static final int TITLE_FADE_TICKS = 60;
  private static final int SCREEN_SETTLE_TICKS = 10;

  /** Mouse wheel notches down: far more than the settings list needs to reach its end. */
  private static final double SCROLL_TO_END = -100.0;

  /**
   * A Santa night ({@link SantaFlight#isSantaNight}) with a full moon (day 8 of the 8-day cycle).
   */
  private static final long SANTA_DAY = 8;

  /** Shots before and after the middle of the crossing, in ticks. */
  private static final int SANTA_SHOT_OFFSET_TICKS = 48;

  /** Facing the moon at mid-crossing: east, 67.5 degrees up. */
  private static final String SANTA_VIEW = "tp @p 50 -58 0 -90 -67.5";

  /** Northern lights fade in over five seconds after the once-a-second biome check. */
  private static final int AURORA_FADE_TICKS = 160;

  @Override
  public void runTest(ClientGameTestContext context) {
    if (DemoGifsClientGameTest.recording()) {
      return;
    }
    context.runOnClient(minecraft -> SnowSettling.setWaitForTests(0));
    context.getInput().resizeWindow(IMAGE_WIDTH, IMAGE_HEIGHT);
    context.runOnClient(
        minecraft -> minecraft.options.renderDistance().set(SHOWCASE_RENDER_DISTANCE));
    context.runOnClient(
        minecraft -> showEveryFeature(HolidayChoice.CHRISTMAS, true, SnowStyle.CAP));
    // Christmas menu: festive splash and falling snow over vanilla's panorama (it fades in).
    context.waitTicks(TITLE_FADE_TICKS);
    context.takeScreenshot("title_screen");
    settingsScreenShots(context);
    try (TestSingleplayerContext world = context.worldBuilder().create()) {
      TestServerContext server = world.getServer();
      buildScene(server);
      context.runOnClient(minecraft -> minecraft.gui.hud.toggle());

      shot(context, server, "tp @p 0 -54 -14 0 22", "overview_day", SETTLE_TICKS);
      shot(context, server, "tp @p -4 -58.5 -4 0 10", "doors_day", SHORT_SETTLE_TICKS);
      shot(context, server, "tp @p 2 -58 -3 0 30", "chests_day", SHORT_SETTLE_TICKS);
      shot(context, server, "tp @p 7 -58 -4 0 15", "creatures_day", SHORT_SETTLE_TICKS);
      shot(context, server, "tp @p 0 -52 -2 0 15", "trees_day", SHORT_SETTLE_TICKS);
      shot(context, server, "tp @p -12.5 -58 -3.5 0 25", "meadow_day", SHORT_SETTLE_TICKS);
      shot(context, server, "tp @p -4 -55.5 -1 0 30", "chest_row_day", SHORT_SETTLE_TICKS);
      shot(context, server, "tp @p -9 -55 4 0 20", "spruce_close_day", SHORT_SETTLE_TICKS);
      shot(context, server, "tp @p -2 -57 9 0 10", "oak_close_day", SHORT_SETTLE_TICKS);
      shot(context, server, "tp @p 3 -47 2 0 50", "cap_above_day", SHORT_SETTLE_TICKS);
      // Snow only outdoors: the hut's stairs, fence, slab and leaves stay bare, the ones outside
      // not.
      shot(context, server, "tp @p -28 -57.5 -10 0 20", "hut_day", SHORT_SETTLE_TICKS);
      shot(context, server, "tp @p -28 -59 -0.6 0 40", "hut_inside_day", SHORT_SETTLE_TICKS);
      // The same trees in the other snow style ("snowy leaves"), then back to the cap.
      context.runOnClient(
          minecraft -> showEveryFeature(HolidayChoice.CHRISTMAS, true, SnowStyle.SNOWY_LEAVES));
      shot(context, server, "tp @p 0 -52 -2 0 15", "snowy_leaves_trees_day", SETTLE_TICKS);
      shot(
          context,
          server,
          "tp @p -9 -55 4 0 20",
          "snowy_leaves_spruce_close_day",
          SHORT_SETTLE_TICKS);
      shot(
          context, server, "tp @p -2 -57 9 0 10", "snowy_leaves_oak_close_day", SHORT_SETTLE_TICKS);
      shot(context, server, "tp @p 3 -47 2 0 50", "snowy_leaves_above_day", SHORT_SETTLE_TICKS);
      shot(context, server, "tp @p -28 -57.5 -10 0 20", "snowy_leaves_hut_day", SHORT_SETTLE_TICKS);
      context.runOnClient(
          minecraft -> showEveryFeature(HolidayChoice.CHRISTMAS, true, SnowStyle.CAP));
      context.waitTicks(SETTLE_TICKS);
      // From below: the underside of the leaves shows no ornaments.
      shot(context, server, "tp @p 12.5 -60 13.5 0 -90", "trees_below_day", SHORT_SETTLE_TICKS);
      shot(context, server, "tp @p 20 -58.5 -4 0 12", "glass_day", SHORT_SETTLE_TICKS);
      shot(context, server, "tp @p 25.5 -58.5 -1.5 0 15", "panes_close_day", SHORT_SETTLE_TICKS);
      shot(context, server, "tp @p 19 -56 1 0 40", "roofs_day", SHORT_SETTLE_TICKS);
      shot(context, server, "tp @p 17 -57.5 3 0 45", "fence_close_day", SHORT_SETTLE_TICKS);
      shot(context, server, "tp @p 28 -58 0 0 12", "people_day", SHORT_SETTLE_TICKS);
      shot(context, server, "tp @p 24.5 -60 3.2 0 0", "snow_golem_close_day", SHORT_SETTLE_TICKS);
      shot(context, server, "tp @p 27.5 -60 3.4 0 0", "villager_close_day", SHORT_SETTLE_TICKS);
      shot(context, server, "tp @p 25.6 -60 5.5 -90 0", "villager_side_day", SHORT_SETTLE_TICKS);
      shot(context, server, "tp @p 30.5 -60 3.4 0 0", "zombie_close_day", SHORT_SETTLE_TICKS);
      shot(context, server, "tp @p 29 -60 7.4 0 0", "fisherman_close_day", SHORT_SETTLE_TICKS);
      shot(context, server, "tp @p 35 -58.5 0.5 0 12", "santa_overview_day", SHORT_SETTLE_TICKS);
      shot(context, server, "tp @p 32.5 -60 4.4 0 0", "santa_close_day", SHORT_SETTLE_TICKS);
      shot(context, server, "tp @p 30.5 -60 6.5 -90 0", "santa_side_day", SHORT_SETTLE_TICKS);
      shot(context, server, "tp @p 35.5 -59.4 3.6 0 8", "reindeer_close_day", SHORT_SETTLE_TICKS);
      shot(context, server, "tp @p 41 -59.4 4 50 8", "reindeer_side_day", SHORT_SETTLE_TICKS);
      shot(context, server, "tp @p 49 -57.5 13 180 15", "yard_day", SHORT_SETTLE_TICKS);
      shot(context, server, "tp @p 47 -58.6 -0.5 0 20", "lanterns_close_day", SHORT_SETTLE_TICKS);
      server.runCommand("tp @p 63 -58.6 1.5 0 12");
      context.waitTicks(SHORT_SETTLE_TICKS);
      context.runOnClient(minecraft -> faceNorth(minecraft, MENAGERIE));
      shot(context, server, "tp @p 63 -58.6 1.5 0 12", "goats_day", SHORT_SETTLE_TICKS);
      shot(context, server, "tp @p 61.5 -59.6 3.2 0 12", "goat_close_day", SHORT_SETTLE_TICKS);
      shot(context, server, "tp @p 58.6 -59.4 4.4 -75 10", "goat_side_day", SHORT_SETTLE_TICKS);
      shot(context, server, "tp @p 70.5 -58.8 2 0 15", "sheep_day", SHORT_SETTLE_TICKS);
      shot(context, server, "tp @p 68.5 -59.6 3.4 -20 10", "sheep_close_day", SHORT_SETTLE_TICKS);
      shot(context, server, "tp @p 67.6 -59.4 8.2 160 15", "sheep_back_day", SHORT_SETTLE_TICKS);
      shot(context, server, "tp @p 77.5 -59 2 0 6", "sweaters_day", SHORT_SETTLE_TICKS);
      shot(context, server, "tp @p 75.5 -60 3.6 0 2", "sweater_close_day", SHORT_SETTLE_TICKS);
      shot(context, server, "tp @p 83.5 -59.4 2.6 0 6", "creepers_day", SHORT_SETTLE_TICKS);
      shot(context, server, "tp @p 66 -59 8 0 6", "monsters_day", SHORT_SETTLE_TICKS);
      shot(
          context, server, "tp @p 61.5 -59.8 10.6 0 0", "zombie_hat_close_day", SHORT_SETTLE_TICKS);
      shot(
          context, server, "tp @p 66 -59.8 10.6 0 0", "skeleton_hat_close_day", SHORT_SETTLE_TICKS);
      shot(context, server, "tp @p 67 -58.4 16.2 0 12", "nether_hats_day", SHORT_SETTLE_TICKS);
      shot(
          context, server, "tp @p 62.5 -59.4 18.6 0 6", "piglin_hat_close_day", SHORT_SETTLE_TICKS);
      shot(context, server, "tp @p 80 -58 7 0 15", "horses_day", SHORT_SETTLE_TICKS);
      shot(context, server, "tp @p 77.4 -59 9.6 35 12", "horse_close_day", SHORT_SETTLE_TICKS);
      shot(context, server, "tp @p 73 -59 12.5 -90 8", "horse_side_day", SHORT_SETTLE_TICKS);
      offerGolemFlower(server);
      shot(context, server, "tp @p 96.5 -59 -2.5 0 15", "pantry_day", SHORT_SETTLE_TICKS);
      shot(context, server, "tp @p 94 -59.5 -0.6 0 35", "food_close_day", SHORT_SETTLE_TICKS);
      shot(context, server, "tp @p 98.5 -59.5 -0.6 0 35", "flowers_close_day", SHORT_SETTLE_TICKS);
      shot(context, server, "tp @p 95 -59.6 1.6 0 5", "item_frames_close_day", SHORT_SETTLE_TICKS);
      offerGolemFlower(server);
      shot(context, server, "tp @p 102 -58.5 -1.5 0 10", "golem_flower_day", SHORT_SETTLE_TICKS);
      shot(
          context,
          server,
          "tp @p 103 -58.6 1.2 0 30",
          "golem_flower_close_day",
          SHORT_SETTLE_TICKS);

      halloweenShots(context, server);

      server.runCommand("time set 18000");
      shot(context, server, "tp @p 0 -54 -14 0 22", "overview_night", SETTLE_TICKS);
      shot(context, server, "tp @p 0 -52 -2 0 15", "trees_night", SHORT_SETTLE_TICKS);
      shot(context, server, "tp @p -9 -55 4 0 20", "spruce_close_night", SHORT_SETTLE_TICKS);
      // Half a light cycle later: the even bulbs are off and the odd ones lit, on every tree.
      context.waitTicks(LIGHT_HALF_CYCLE_TICKS);
      context.takeScreenshot("spruce_close_night_later");
      shot(context, server, "tp @p -2 -57 9 0 10", "oak_close_night", SHORT_SETTLE_TICKS);
      shot(context, server, "tp @p -4 -58.5 -4 0 10", "doors_night", SHORT_SETTLE_TICKS);
      shot(context, server, "tp @p 20 -58.5 -4 0 12", "glass_night", SHORT_SETTLE_TICKS);
      shot(context, server, "tp @p 19 -56 1 0 40", "roofs_night", SHORT_SETTLE_TICKS);
      shot(context, server, "tp @p 28 -58 0 0 12", "people_night", SHORT_SETTLE_TICKS);
      shot(context, server, "tp @p 36.75 -59.2 2 0 8", "reindeer_night", SHORT_SETTLE_TICKS);
      shot(context, server, "tp @p 49 -57.5 13 180 15", "yard_night", SHORT_SETTLE_TICKS);
      context.waitTicks(LIGHT_HALF_CYCLE_TICKS);
      context.takeScreenshot("yard_night_later");
      shot(context, server, "tp @p 47 -58.6 -0.5 0 20", "lanterns_close_night", SHORT_SETTLE_TICKS);
      shot(context, server, "tp @p 63 -59 2 0 8", "goats_night", SHORT_SETTLE_TICKS);
      santaShots(context, server);
      halloweenNightShots(context, server);
      // Northern lights only show where it snows: the far east of the scene becomes a snowy biome
      // (fillbiome needs the chunks loaded, so it runs once the player is there).
      server.runCommand("tp @p 120 -58 0 180 -25");
      context.waitTicks(SHORT_SETTLE_TICKS);
      server.runCommand("fillbiome 112 -64 -8 127 -49 7 minecraft:snowy_plains");
      shot(context, server, "tp @p 120 -58 0 180 -25", "aurora_night", AURORA_FADE_TICKS);
      shot(context, server, "tp @p 120 -58 0 150 -45", "aurora_high_night", SHORT_SETTLE_TICKS);
      context.waitTicks(LIGHT_HALF_CYCLE_TICKS * 5);
      context.takeScreenshot("aurora_high_night_later");
      // Same view with vanilla light colour, to compare the warm light.
      context.runOnClient(
          minecraft -> showEveryFeature(HolidayChoice.CHRISTMAS, false, SnowStyle.CAP));
      shot(context, server, "tp @p 19 -56 1 0 40", "roofs_night_vanilla_light", SHORT_SETTLE_TICKS);
      context.runOnClient(
          minecraft -> showEveryFeature(HolidayChoice.CHRISTMAS, true, SnowStyle.CAP));

      context.runOnClient(minecraft -> minecraft.gui.hud.toggle());
    }
  }

  /**
   * Santa's sleigh crossing the moon, time frozen just before, at and just after mid-crossing; the
   * night is then set back for the shots that follow.
   */
  private static void santaShots(ClientGameTestContext context, TestServerContext server) {
    if (!SantaFlight.isSantaNight(SANTA_DAY)) {
      throw new AssertionError("Day " + SANTA_DAY + " is no longer a Santa night");
    }
    long middle = SANTA_DAY * SantaFlight.TICKS_PER_DAY + SantaFlight.MIDDLE_TICK;
    server.runCommand("time set " + (middle - SANTA_SHOT_OFFSET_TICKS));
    shot(context, server, SANTA_VIEW, "santa_sleigh_before_night", SHORT_SETTLE_TICKS);
    server.runCommand("time set " + middle);
    shot(context, server, SANTA_VIEW, "santa_sleigh_moon_night", SHORT_SETTLE_TICKS);
    server.runCommand("time set " + (middle + SANTA_SHOT_OFFSET_TICKS));
    shot(context, server, SANTA_VIEW, "santa_sleigh_after_night", SHORT_SETTLE_TICKS);
    server.runCommand("time set 18000");
  }

  /**
   * Halloween at night: the witch on the sleigh's flight (same night, mid-crossing), the spooky
   * trees' cobwebs, and the jack o'lanterns; the Christmas look is restored after.
   */
  private static void halloweenNightShots(ClientGameTestContext context, TestServerContext server) {
    context.runOnClient(
        minecraft -> showEveryFeature(HolidayChoice.HALLOWEEN, true, SnowStyle.CAP));
    server.runCommand(
        "time set " + (SANTA_DAY * SantaFlight.TICKS_PER_DAY + SantaFlight.MIDDLE_TICK));
    shot(context, server, SANTA_VIEW, "halloween_witch_moon_night", SHORT_SETTLE_TICKS);
    server.runCommand("time set 18000");
    shot(context, server, "tp @p 0 -52 -2 0 15", "halloween_trees_night", SETTLE_TICKS);
    shot(context, server, "tp @p -2 -57 9 0 10", "halloween_oak_close_night", SHORT_SETTLE_TICKS);
    shot(context, server, PUMPKIN_VIEW, "halloween_pumpkins_night", SHORT_SETTLE_TICKS);
    nightVisitorShots(context, server);
    context.runOnClient(
        minecraft -> showEveryFeature(HolidayChoice.CHRISTMAS, true, SnowStyle.CAP));
  }

  /** Looking south from x 141.5, z -2: the visitors are sent ahead, on the camera's line. */
  private static final double VISITOR_X = 141.5;

  private static final double SPIRIT_Z = 5.0;
  private static final double FLOCK_Z = 12.0;
  private static final double FLOCK_EYE_Y = -57.8;

  /** A flock needs FLOCK_REACH / speed ticks (about 148) to reach the middle of its crossing. */
  private static final int FLOCK_MIDDLE_TICKS = 148;

  /** The spirit fades in over 40 ticks. */
  private static final int SPIRIT_FADE_IN_TICKS = 45;

  private static final int VISITOR_SHOTS = 3;

  /**
   * Night visitors, sent on purpose in front of the camera (their own schedule is minutes apart): a
   * spirit over the pumpkin field, then bat flocks crossing overhead.
   */
  private static void nightVisitorShots(ClientGameTestContext context, TestServerContext server) {
    server.runCommand(PUMPKIN_VIEW);
    context.waitTicks(SHORT_SETTLE_TICKS);
    context.runOnClient(
        minecraft -> HalloweenNight.sendSpiritAt(minecraft, minecraft.level, VISITOR_X, SPIRIT_Z));
    context.waitTicks(SPIRIT_FADE_IN_TICKS);
    context.takeScreenshot("halloween_spirit_night");
    context.waitTicks(SPIRIT_FADE_IN_TICKS);
    context.takeScreenshot("halloween_spirit_later_night");
    server.runCommand("tp @p 141.5 -59.4 -2 0 -25");
    for (int i = 1; i <= VISITOR_SHOTS; i++) {
      context.waitTicks(SHORT_SETTLE_TICKS);
      context.runOnClient(
          minecraft ->
              HalloweenNight.sendFlock(
                  minecraft, minecraft.level, VISITOR_X, FLOCK_EYE_Y, FLOCK_Z, 1.0));
      context.waitTicks(FLOCK_MIDDLE_TICKS);
      context.takeScreenshot("halloween_bats_" + i + "_night");
    }
  }

  private static final String PUMPKIN_VIEW = "tp @p 141.5 -59.4 -2 0 8";
  private static final String FENCE_VIEW = "tp @p 154.5 -59 1 0 15";

  /**
   * Two blocks from the fence, so a single web (one gap in four has one) is big enough to judge.
   */
  private static final String FENCE_CLOSE_VIEW = "tp @p 154 -59.3 4 0 15";

  private static final String PARADE_VIEW = "tp @p 175.5 -59 -8 0 5";
  private static final String PARADE_BACK_VIEW = "tp @p 175.5 -58 19 180 8";

  /**
   * Every feature of {@code holiday} on, every tree decorated, in snow style {@code snowStyle};
   * {@code warmLight} off shows vanilla's light colour.
   */
  static void showEveryFeature(HolidayChoice holiday, boolean warmLight, SnowStyle snowStyle) {
    FestiveSeasonsSettings defaults = FestiveSeasonsSettings.DEFAULTS;
    FestiveSeasonsState.update(
        new FestiveSeasonsSettings(
            defaults.schemaVersion(),
            holiday,
            defaults.snowyLeaves(),
            defaults.decoratedTrees(),
            ALL_TREES,
            defaults.doorWreaths(),
            defaults.scarves(),
            defaults.festiveChests(),
            defaults.coldColours(),
            defaults.frostedGlass(),
            defaults.snowGolems(),
            defaults.santaHats(),
            defaults.snowyRoofs(),
            warmLight,
            defaults.santaTrader(),
            defaults.garlands(),
            defaults.reindeerGoats(),
            defaults.christmasSweaters(),
            defaults.monsterHats(),
            defaults.horseBells(),
            defaults.christmasFood(),
            defaults.poinsettias(),
            defaults.northernLights(),
            defaults.santaSleigh(),
            defaults.christmasMenu(),
            defaults.tinsel(),
            snowStyle,
            defaults.pumpkinFaces(),
            defaults.fenceCobwebs(),
            defaults.villagerCostumes(),
            defaults.mobCostumes(),
            defaults.spookyTrees(),
            defaults.witchFlight(),
            defaults.batFlocks(),
            defaults.nightSpirits(),
            defaults.coffinChests(),
            defaults.leafWreaths(),
            defaults.petCostumes(),
            defaults.bloodMoon(),
            defaults.reaperTrader(),
            defaults.paperGarlands(),
            defaults.watchingEyes(),
            defaults.halloweenMenu(),
            defaults.halloweenSounds(),
            defaults.sleighBells()));
  }

  /** The settings screen: each tab from its top, then the Christmas one scrolled to its end. */
  private static void settingsScreenShots(ClientGameTestContext context) {
    context.setScreen(() -> new FestiveSeasonsSettingsScreen(null));
    context.waitTicks(SCREEN_SETTLE_TICKS);
    context.takeScreenshot("settings_general");
    openTab(context, 2);
    context.takeScreenshot("settings_halloween");
    openTab(context, 1);
    context.takeScreenshot("settings_christmas");
    context.getInput().setCursorPos(IMAGE_WIDTH / 4.0, IMAGE_HEIGHT / 2.0);
    context.getInput().scroll(SCROLL_TO_END);
    context.waitTicks(SCREEN_SETTLE_TICKS);
    context.takeScreenshot("settings_christmas_end");
    context.setScreen(() -> null);
  }

  /** Clicks tab {@code index} of the three: they share the middle of the header evenly. */
  private static void openTab(ClientGameTestContext context, int index) {
    context.getInput().setCursorPos(IMAGE_WIDTH * (0.21 + 0.29 * index), IMAGE_HEIGHT / 20.0);
    context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
    context.waitTicks(SCREEN_SETTLE_TICKS);
  }

  /**
   * Halloween by day, then the same views with no holiday for comparison; the Christmas look is
   * restored afterwards.
   */
  private static void halloweenShots(ClientGameTestContext context, TestServerContext server) {
    context.runOnClient(
        minecraft -> showEveryFeature(HolidayChoice.HALLOWEEN, true, SnowStyle.CAP));
    shot(context, server, "tp @p 0 -54 -14 0 22", "halloween_overview_day", SETTLE_TICKS);
    shot(context, server, "tp @p 0 -52 -2 0 15", "halloween_trees_day", SHORT_SETTLE_TICKS);
    shot(context, server, "tp @p -2 -57 9 0 10", "halloween_oak_close_day", SHORT_SETTLE_TICKS);
    shot(context, server, "tp @p -28 -57.5 -10 0 20", "halloween_hut_day", SHORT_SETTLE_TICKS);
    placePumpkinWall(context, server);
    shot(context, server, PUMPKIN_VIEW, "halloween_pumpkins_day", SHORT_SETTLE_TICKS);
    placeFences(context, server);
    shot(context, server, FENCE_VIEW, "halloween_fences_day", SHORT_SETTLE_TICKS);
    shot(context, server, FENCE_CLOSE_VIEW, "halloween_fences_close_day", SHORT_SETTLE_TICKS);
    summonCostumeParade(context, server);
    shot(context, server, PARADE_VIEW, "halloween_costumes_day", SHORT_SETTLE_TICKS);
    for (int first = 0; first < PARADE_PROFESSIONS.length; first += PARADE_GROUP) {
      int last = Math.min(first + PARADE_GROUP, PARADE_PROFESSIONS.length) - 1;
      double middle = PARADE_FIRST_X + (first + last) * PARADE_STEP / 2;
      shot(
          context,
          server,
          "tp @p " + middle + " -59.6 1.5 0 4",
          "halloween_costumes_close_" + (first / PARADE_GROUP + 1) + "_day",
          SHORT_SETTLE_TICKS);
      shot(
          context,
          server,
          "tp @p " + middle + " -59.2 10.5 180 6",
          "halloween_costumes_back_" + (first / PARADE_GROUP + 1) + "_day",
          SHORT_SETTLE_TICKS);
    }
    shot(context, server, PARADE_BACK_VIEW, "halloween_costumes_back_day", SHORT_SETTLE_TICKS);
    context.runOnClient(minecraft -> showEveryFeature(HolidayChoice.NONE, true, SnowStyle.CAP));
    shot(context, server, "tp @p 0 -54 -14 0 22", "vanilla_overview_day", SETTLE_TICKS);
    shot(context, server, "tp @p 0 -52 -2 0 15", "vanilla_trees_day", SHORT_SETTLE_TICKS);
    shot(context, server, PUMPKIN_VIEW, "vanilla_pumpkins_day", SHORT_SETTLE_TICKS);
    shot(context, server, FENCE_VIEW, "vanilla_fences_day", SHORT_SETTLE_TICKS);
    context.runOnClient(
        minecraft -> showEveryFeature(HolidayChoice.CHRISTMAS, true, SnowStyle.CAP));
  }

  /**
   * Ten carved pumpkins with ten jack o'lanterns on top, faces north towards {@link #PUMPKIN_VIEW}:
   * enough positions to show every face. Placed after the player arrives (setblock needs loaded
   * chunks).
   */
  private static void placePumpkinWall(ClientGameTestContext context, TestServerContext server) {
    server.runCommand(PUMPKIN_VIEW);
    context.waitTicks(SHORT_SETTLE_TICKS);
    server.runCommand("fill 137 -60 6 146 -60 6 minecraft:carved_pumpkin[facing=north]");
    server.runCommand("fill 137 -59 6 146 -59 6 minecraft:jack_o_lantern[facing=north]");
  }

  /** A long oak fence turning a corner, so webs show on both kinds of arms. */
  private static void placeFences(ClientGameTestContext context, TestServerContext server) {
    server.runCommand(FENCE_VIEW);
    context.waitTicks(SHORT_SETTLE_TICKS);
    server.runCommand("fill 150 -60 6 159 -60 6 minecraft:oak_fence");
    server.runCommand("fill 159 -60 7 159 -60 10 minecraft:oak_fence");
    server.runCommand("fill 150 -60 7 150 -60 10 minecraft:spruce_fence");
  }

  /** One villager of every profession (one costume each), in a row facing the camera. */
  private static void summonCostumeParade(ClientGameTestContext context, TestServerContext server) {
    server.runCommand(PARADE_VIEW);
    context.waitTicks(SHORT_SETTLE_TICKS);
    for (int index = 0; index < PARADE_PROFESSIONS.length; index++) {
      double x = PARADE_FIRST_X + index * PARADE_STEP;
      summon(server, "villager", x, 5.5, villager(PARADE_PROFESSIONS[index], "plains"));
    }
    context.waitTicks(SHORT_SETTLE_TICKS);
    context.runOnClient(minecraft -> faceNorth(minecraft, PARADE));
  }

  static void shot(
      ClientGameTestContext context,
      TestServerContext server,
      String teleport,
      String name,
      int settleTicks) {
    server.runCommand(teleport);
    context.waitTicks(settleTicks);
    context.takeScreenshot(name);
  }

  private static void buildScene(TestServerContext server) {
    server.runCommand("gamemode creative @p");
    server.runCommand("gamerule advance_time false");
    server.runCommand("gamerule advance_weather false");
    server.runCommand("time set 6000");
    server.runCommand("weather clear");
    server.runOnServer(
        minecraftServer -> {
          ServerPlayer player = minecraftServer.getPlayerList().getPlayers().getFirst();
          player.getAbilities().flying = true;
          player.onUpdateAbilities();
        });

    tree(server, "spruce", -9, 10);
    tree(server, "oak", -2, 14);
    tree(server, "birch", 5, 11);
    tree(server, "fancy_oak", 12, 16);
    tree(server, "dark_oak", -16, 18);
    tree(server, "cherry", 19, 12);
    tree(server, "pine", -4, 24);
    tree(server, "acacia", 8, 26);

    door(server, -7, "oak_door", "left", false);
    door(server, -5, "spruce_door", "left", false);
    door(server, -3, "birch_door", "right", true);
    door(server, -1, "dark_oak_door", "left", false);

    // Chests face the camera (north). A double chest pairs LEFT with the block clockwise of its
    // facing (ChestBlock#getConnectedDirection): for north that is east, so RIGHT sits east.
    server.runCommand("setblock 1 " + GROUND + " 1 minecraft:chest[facing=north,type=single]");
    server.runCommand("setblock 3 " + GROUND + " 1 minecraft:chest[facing=north,type=left]");
    server.runCommand("setblock 4 " + GROUND + " 1 minecraft:chest[facing=north,type=right]");
    server.runCommand(
        "setblock 6 " + GROUND + " 1 minecraft:trapped_chest[facing=north,type=single]");
    server.runCommand("setblock 1 " + GROUND + " 3 minecraft:chest[facing=north,type=single]");
    // Single chests at positions picked so that all thirteen wrappings show (ChestVariants
    // hashes the position): pairs of x, z.
    int[] chestSpots = {
      2, 8, -7, 8, -8, 7, -12, 8, -2, 7, -9, 7, -9, 8, -12, 7, -8, 8, -1, 8, 4, 8, -11, 8, -10, 7
    };
    for (int index = 0; index < chestSpots.length; index += 2) {
      server.runCommand(
          "setblock "
              + chestSpots[index]
              + " "
              + GROUND
              + " "
              + chestSpots[index + 1]
              + " minecraft:chest[facing=north,type=single]");
    }

    server.runCommand(
        "summon minecraft:iron_golem 9 " + GROUND + " 3 {NoAI:1b,Rotation:[180f,0f]}");
    server.runCommand("summon minecraft:wolf 6.5 " + GROUND + " 3 {NoAI:1b,Rotation:[180f,0f]}");
    server.runCommand(
        "summon minecraft:cat 7.5 " + GROUND + " 0 {NoAI:1b,Rotation:[160f,0f],variant:\"red\"}");
    buildMeadow(server);
    buildWinterStreet(server);
    buildHut(server);
    buildYard(server);
    buildMenagerie(server);
    buildPantry(server);
    server.runOnServer(
        minecraftServer -> {
          ServerPlayer player = minecraftServer.getPlayerList().getPlayers().getFirst();
          for (TamableAnimal animal :
              minecraftServer
                  .overworld()
                  .getEntitiesOfClass(TamableAnimal.class, new AABB(0, -64, -4, 16, -50, 8))) {
            animal.tame(player);
          }
        });
  }

  /** Snowy plants on the snowy grass: short grass, ferns, tall grass and large ferns. */
  private static void buildMeadow(TestServerContext server) {
    String[] singles = {"short_grass", "fern"};
    for (int x = -15; x <= -10; x++) {
      for (int z = 0; z <= 4; z++) {
        if ((x + z) % 3 == 0) {
          String plant = (x + z) % 2 == 0 ? "tall_grass" : "large_fern";
          server.runCommand(
              "setblock " + x + " " + GROUND + " " + z + " minecraft:" + plant + "[half=lower]");
          server.runCommand(
              "setblock "
                  + x
                  + " "
                  + (GROUND + 1)
                  + " "
                  + z
                  + " minecraft:"
                  + plant
                  + "[half=upper]");
        } else {
          String plant = singles[Math.floorMod(x * 7 + z, singles.length)];
          server.runCommand("setblock " + x + " " + GROUND + " " + z + " minecraft:" + plant);
        }
      }
    }
  }

  /** Glass, panes, fences, walls, stairs, slabs and townsfolk east of the main scene. */
  private static void buildWinterStreet(TestServerContext server) {
    int top = GROUND + 2;
    // A 3x3 clear window, a red column and a 2x3 blue window, side by side.
    server.runCommand("fill 16 " + GROUND + " 0 18 " + top + " 0 minecraft:glass");
    server.runCommand("fill 19 " + GROUND + " 0 19 " + top + " 0 minecraft:red_stained_glass");
    server.runCommand(
        "fill 20 " + GROUND + " 0 21 " + top + " 0 minecraft:light_blue_stained_glass");
    // Panes two high: a straight run of mixed colours turning a corner, and a lone post.
    String[] panes = {
      "glass_pane[east=true]",
      "red_stained_glass_pane[east=true,west=true]",
      "glass_pane[east=true,west=true]",
      "lime_stained_glass_pane[east=true,west=true]",
      "glass_pane[west=true,south=true]"
    };
    for (int index = 0; index < panes.length; index++) {
      for (int y = GROUND; y <= GROUND + 1; y++) {
        setBlock(server, 23 + index, y, 0, panes[index]);
        if (index == panes.length - 1) {
          setBlock(server, 27, y, 1, "glass_pane[north=true]");
        }
      }
    }
    setBlock(server, 29, GROUND, 0, "glass_pane");
    // Fence run, low wall with posts at both ends, stairs (bottom and top half) and slabs.
    for (int x = 16; x <= 20; x++) {
      String sides = x == 16 ? "[east=true]" : x == 20 ? "[west=true]" : "[east=true,west=true]";
      setBlock(server, x, GROUND, 4, "oak_fence" + sides);
      String wall =
          x == 16
              ? "[up=true,east=low]"
              : x == 20 ? "[up=true,west=low]" : "[up=false,east=low,west=low]";
      setBlock(server, x, GROUND, 6, "cobblestone_wall" + wall);
    }
    setBlock(server, 16, GROUND, 8, "oak_stairs[facing=south]");
    setBlock(server, 17, GROUND, 8, "oak_stairs[facing=south]");
    setBlock(server, 18, GROUND, 8, "stone_brick_stairs[facing=east]");
    setBlock(server, 19, GROUND, 8, "oak_stairs[facing=north,half=top]");
    setBlock(server, 20, GROUND, 8, "stone_slab[type=bottom]");
    setBlock(server, 21, GROUND, 8, "spruce_slab[type=top]");
    // Warm light at night: torches and lanterns along the street.
    setBlock(server, 18, GROUND, 2, "torch");
    setBlock(server, 22, GROUND, 5, "lantern");
    setBlock(server, 26, GROUND, 2, "lantern");
    setBlock(server, 31, GROUND, 2, "torch");
    // Townsfolk facing the camera (north). The zombie villager stands under a slab: no sunburn.
    server.runCommand(
        "summon minecraft:snow_golem 24.5 " + GROUND + " 5.5 {NoAI:1b,Rotation:[180f,0f]}");
    server.runCommand(
        "summon minecraft:villager 27.5 "
            + GROUND
            + " 5.5 {NoAI:1b,Rotation:[180f,0f],VillagerData:{profession:\"minecraft:farmer\","
            + "type:\"minecraft:plains\",level:2}}");
    server.runCommand(
        "summon minecraft:villager 26 "
            + GROUND
            + " 7.5 {NoAI:1b,Rotation:[200f,0f],VillagerData:{profession:\"minecraft:librarian\","
            + "type:\"minecraft:snow\",level:3}}");
    setBlock(server, 30, GROUND + 3, 5, "stone_slab[type=bottom]");
    server.runCommand(
        "summon minecraft:zombie_villager 30.5 "
            + GROUND
            + " 5.5 {NoAI:1b,PersistenceRequired:1b,Rotation:[180f,0f],"
            + "VillagerData:{profession:\"minecraft:fisherman\",type:\"minecraft:taiga\",level:1}}");
    server.runCommand(
        "summon minecraft:villager 29 "
            + GROUND
            + " 9.5 {NoAI:1b,Rotation:[180f,0f],VillagerData:{profession:\"minecraft:fisherman\","
            + "type:\"minecraft:plains\",level:1}}");
    server.runCommand(
        "summon minecraft:wandering_trader 32.5 " + GROUND + " 6.5 {NoAI:1b,Rotation:[180f,0f]}");
    // The trader's two llamas, drawn as reindeer (one with the red nose).
    server.runCommand(
        "summon minecraft:trader_llama 35.5 " + GROUND + " 6.5 {NoAI:1b,Rotation:[180f,0f]}");
    server.runCommand(
        "summon minecraft:trader_llama 38 " + GROUND + " 6.5 {NoAI:1b,Rotation:[180f,0f]}");
  }

  /** A roofed hut: snow must show on the row outside it and never on the same row inside. */
  private static void buildHut(TestServerContext server) {
    int roof = GROUND + 4;
    // Plank walls (x -31..-25, z -1..5) under a plank roof, a wide doorway in the north wall.
    server.runCommand("fill -31 " + GROUND + " -1 -25 " + (roof - 1) + " 5 minecraft:oak_planks");
    server.runCommand("fill -30 " + GROUND + " 0 -26 " + (roof - 1) + " 4 minecraft:air");
    server.runCommand("fill -31 " + roof + " -1 -25 " + roof + " 5 minecraft:oak_planks");
    server.runCommand("fill -29 " + GROUND + " -1 -27 " + (GROUND + 2) + " -1 minecraft:air");
    furnish(server, 2);
    furnish(server, -5);
  }

  /** Stairs, fence, bottom slab and a leaves block in a row along z {@code z}. */
  private static void furnish(TestServerContext server, int z) {
    setBlock(server, -30, GROUND, z, "oak_stairs[facing=east]");
    setBlock(server, -29, GROUND, z, "oak_fence");
    setBlock(server, -28, GROUND, z, "oak_slab[type=bottom]");
    setBlock(server, -27, GROUND, z, "cobblestone_wall");
    setBlock(server, -26, GROUND, z, "oak_leaves[persistent=true]");
  }

  /**
   * A fence line turning a corner, a small roof of stairs over a plank wall (its eave row and a row
   * of upside-down stairs carry garlands), lanterns standing, on a post and hanging, and a bell.
   */
  private static void buildYard(TestServerContext server) {
    for (int x = 44; x <= 50; x++) {
      String sides =
          x == 44 ? "[east=true]" : x == 50 ? "[west=true,south=true]" : "[east=true,west=true]";
      setBlock(server, x, GROUND, 2, "oak_fence" + sides);
    }
    setBlock(server, 50, GROUND, 3, "oak_fence[north=true]");
    server.runCommand("fill 45 " + GROUND + " 6 51 " + (GROUND + 2) + " 6 minecraft:spruce_planks");
    server.runCommand(
        "fill 45 "
            + (GROUND + 3)
            + " 6 51 "
            + (GROUND + 3)
            + " 6 minecraft:spruce_stairs[facing=north]");
    server.runCommand(
        "fill 45 "
            + (GROUND + 2)
            + " 7 51 "
            + (GROUND + 2)
            + " 7 minecraft:spruce_stairs[facing=north]");
    server.runCommand(
        "fill 53 "
            + (GROUND + 2)
            + " 6 55 "
            + (GROUND + 2)
            + " 6 minecraft:stone_brick_stairs[facing=north,half=top]");
    setBlock(server, 44, GROUND + 1, 2, "lantern");
    setBlock(server, 48, GROUND + 1, 7, "lantern[hanging=true]");
    setBlock(server, 46, GROUND, 4, "soul_lantern");
    setBlock(server, 48, GROUND, 4, "bell[attachment=floor,facing=north]");
  }

  /**
   * Lote 5 creatures, all facing the camera (north): goats (one without its left horn), sheep
   * (white, dyed red, sheared white), villagers of three professions, a creeper and a charged one;
   * behind them hatted monsters (each under a slab so the sun does not burn it, one zombie wearing
   * a helmet: no Santa hat), then a horse, a saddled horse in armor, a donkey and a mule.
   */
  private static void buildMenagerie(TestServerContext server) {
    summon(server, "goat", 61.5, 5.5, "");
    summon(server, "goat", 64.5, 5.5, ",HasLeftHorn:0b");
    summon(server, "sheep", 68.5, 5.5, ",Color:0b");
    summon(server, "sheep", 70.5, 5.5, ",Color:14b");
    summon(server, "sheep", 72.5, 5.5, ",Color:0b,Sheared:1b");
    summon(server, "villager", 75.5, 5.5, villager("farmer", "plains"));
    summon(server, "villager", 77.5, 5.5, villager("librarian", "snow"));
    summon(server, "villager", 79.5, 5.5, villager("nitwit", "desert"));
    summon(server, "creeper", 82.5, 5.5, ",PersistenceRequired:1b");
    summon(server, "creeper", 84.5, 5.5, ",PersistenceRequired:1b,powered:1b");
    String[] monsters = {"zombie", "husk", "drowned", "skeleton", "stray", "wither_skeleton"};
    for (int index = 0; index < monsters.length; index++) {
      double x = 61.5 + index * 1.5;
      setBlock(server, (int) Math.floor(x), GROUND + 4, 12, "stone_slab[type=bottom]");
      summon(server, monsters[index], x, 12.5, ",PersistenceRequired:1b");
    }
    // Nether mobs (piglins in Santa hats, hoglins bare); immune to zombification in the overworld.
    String[] nether = {"piglin", "piglin_brute", "zombified_piglin", "hoglin", "zoglin"};
    double[] netherX = {61.5, 63.5, 65.5, 68.5, 72.5};
    for (int index = 0; index < nether.length; index++) {
      summon(
          server,
          nether[index],
          netherX[index],
          20.5,
          ",PersistenceRequired:1b,IsImmuneToZombification:1b");
    }
    setBlock(server, 71, GROUND + 4, 12, "stone_slab[type=bottom]");
    summon(
        server,
        "zombie",
        71.5,
        12.5,
        ",PersistenceRequired:1b,equipment:{head:{id:\"minecraft:iron_helmet\",count:1}}");
    summon(server, "horse", 75.5, 12.5, ",Tame:1b,Variant:2");
    summon(
        server,
        "horse",
        78.5,
        12.5,
        ",Tame:1b,Variant:0,equipment:{saddle:{id:\"minecraft:saddle\",count:1},"
            + "body:{id:\"minecraft:diamond_horse_armor\",count:1}}");
    summon(server, "donkey", 81.5, 12.5, ",Tame:1b");
    summon(server, "mule", 84.5, 12.5, ",Tame:1b");
    // Without AI nothing turns the body and head towards Rotation: face them all north by hand.
    server.runOnServer(
        minecraftServer -> {
          for (Mob mob : minecraftServer.overworld().getEntitiesOfClass(Mob.class, MENAGERIE)) {
            mob.setYRot(FACING_NORTH);
            mob.setYBodyRot(FACING_NORTH);
            mob.setYHeadRot(FACING_NORTH);
          }
        });
  }

  /**
   * Lote 6: placed cakes (whole and bitten), a poppy and a potted poppy, item frames on a plank
   * wall holding a cookie, a pumpkin pie, a cake and a poppy, and an iron golem holding out a
   * poppy.
   */
  private static void buildPantry(TestServerContext server) {
    server.runCommand("fill 92 " + GROUND + " 4 99 " + (GROUND + 2) + " 4 minecraft:spruce_planks");
    String[] items = {"cookie", "pumpkin_pie", "cake", "poppy"};
    for (int index = 0; index < items.length; index++) {
      server.runCommand(
          "summon minecraft:item_frame "
              + (93 + index * 2)
              + " "
              + (GROUND + 1)
              + " 3 {Facing:2b,Fixed:1b,Item:{id:\"minecraft:"
              + items[index]
              + "\",count:1}}");
    }
    setBlock(server, 93, GROUND, 1, "cake");
    setBlock(server, 95, GROUND, 1, "cake[bites=3]");
    setBlock(server, 97, GROUND, 1, "poppy");
    setBlock(server, 99, GROUND, 1, "potted_poppy");
    server.runCommand(
        "summon minecraft:iron_golem 102.5 " + GROUND + " 3.5 {NoAI:1b,Rotation:[180f,0f]}");
  }

  /** The golem holds out its poppy for 400 ticks ({@code IronGolem#offerFlower}). */
  private static void offerGolemFlower(TestServerContext server) {
    server.runOnServer(
        minecraftServer -> {
          for (IronGolem golem :
              minecraftServer.overworld().getEntitiesOfClass(IronGolem.class, PANTRY)) {
            golem.setYRot(FACING_NORTH);
            golem.setYBodyRot(FACING_NORTH);
            golem.setYHeadRot(FACING_NORTH);
            golem.offerFlower(true);
          }
        });
  }

  /**
   * The client never turns a still mob without AI to its Rotation (only its head follows the
   * server): set the body and head of every menagerie mob to face north once it is loaded.
   */
  static void faceNorth(Minecraft minecraft, AABB area) {
    for (LivingEntity entity : minecraft.level.getEntitiesOfClass(LivingEntity.class, area)) {
      entity.setYBodyRot(FACING_NORTH);
      entity.yBodyRotO = FACING_NORTH;
      entity.setYHeadRot(FACING_NORTH);
      entity.yHeadRotO = FACING_NORTH;
    }
  }

  static String villager(String profession, String type) {
    return ",VillagerData:{profession:\"minecraft:"
        + profession
        + "\",type:\"minecraft:"
        + type
        + "\",level:2}";
  }

  /** Summons a still mob facing north; {@code extraNbt} starts with a comma when not empty. */
  static void summon(TestServerContext server, String type, double x, double z, String extraNbt) {
    server.runCommand(
        "summon minecraft:"
            + type
            + " "
            + x
            + " "
            + GROUND
            + " "
            + z
            + " {NoAI:1b,Rotation:[180f,0f]"
            + extraNbt
            + "}");
  }

  static void setBlock(TestServerContext server, int x, int y, int z, String block) {
    server.runCommand("setblock " + x + " " + y + " " + z + " minecraft:" + block);
  }

  static void tree(TestServerContext server, String feature, int x, int z) {
    server.runCommand("place feature minecraft:" + feature + " " + x + " " + GROUND + " " + z);
  }

  private static void door(
      TestServerContext server, int x, String door, String hinge, boolean open) {
    String state = "[facing=north,hinge=" + hinge + ",open=" + open + ",half=";
    server.runCommand("setblock " + x + " " + GROUND + " 1 minecraft:" + door + state + "lower]");
    server.runCommand(
        "setblock " + x + " " + (GROUND + 1) + " 1 minecraft:" + door + state + "upper]");
  }
}
