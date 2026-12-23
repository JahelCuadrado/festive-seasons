package com.einsteinmods.festiveseasons.gametest;

import com.einsteinmods.festiveseasons.client.FestiveLook;
import com.einsteinmods.festiveseasons.client.FestiveSeasonsState;
import com.einsteinmods.festiveseasons.client.model.SnowSettling;
import com.einsteinmods.festiveseasons.client.model.SnowySpriteSource;
import com.einsteinmods.festiveseasons.core.HolidayChoice;
import com.einsteinmods.festiveseasons.core.SnowStyle;
import java.time.Month;
import java.time.MonthDay;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

/**
 * Dev-only shots of the snow while it grows (5 December): a superflat field of grass plus strips of
 * stone, sand, leaves and short grass, close up and towards the horizon, and a row of raised blocks
 * for the snowy edge on their sides; then the same at full cover. Saved as {@code ramp_*} in {@code
 * build/run/clientGameTest/screenshots}.
 */
public final class SnowRampClientGameTest implements FabricClientGameTest {
  private static final int IMAGE_WIDTH = 854;
  private static final int IMAGE_HEIGHT = 480;
  private static final int RENDER_DISTANCE = 8;
  private static final int RELOAD_TICKS = 200;
  private static final int SETTLE_TICKS = 60;

  /** Changing dimension and meshing the End's chunks takes longer than a teleport. */
  private static final int END_TICKS = 100;

  /** Longer than {@link #SETTLE_TICKS}, so the first shot still shows them bare. */
  private static final int FRESH_TICKS = 200;

  private static final MonthDay GROWING_DAY = MonthDay.of(Month.DECEMBER, 5);
  private static final MonthDay FULL_COVER_DAY = MonthDay.of(Month.DECEMBER, 15);

  @Override
  public void runTest(ClientGameTestContext context) {
    if (DemoGifsClientGameTest.recording()) {
      return;
    }
    context.runOnClient(minecraft -> SnowSettling.setWaitForTests(0));
    context.getInput().resizeWindow(IMAGE_WIDTH, IMAGE_HEIGHT);
    // Outside Christmas the snowy copies are not built; switching to it in the settings builds
    // them.
    context.runOnClient(
        minecraft -> {
          ShowcaseClientGameTest.showEveryFeature(HolidayChoice.HALLOWEEN, true, SnowStyle.CAP);
          minecraft.reloadResourcePacks();
        });
    context.waitTicks(RELOAD_TICKS);
    context.runOnClient(minecraft -> expectCopies(false));
    context.runOnClient(
        minecraft -> {
          minecraft.options.renderDistance().set(RENDER_DISTANCE);
          FestiveSeasonsState.setTestDay(GROWING_DAY);
          ShowcaseClientGameTest.showEveryFeature(HolidayChoice.CHRISTMAS, true, SnowStyle.CAP);
        });
    context.waitTicks(RELOAD_TICKS);
    context.runOnClient(minecraft -> expectCopies(true));
    try (TestSingleplayerContext world = context.worldBuilder().create()) {
      TestServerContext server = world.getServer();
      server.runCommand("fill 0 -61 4 3 -61 40 minecraft:stone");
      server.runCommand("fill 4 -61 4 7 -61 40 minecraft:sand");
      server.runCommand("fill 8 -61 4 11 -61 40 minecraft:oak_leaves[persistent=true]");
      server.runCommand("fill 12 -60 4 15 -60 40 minecraft:short_grass");
      // Raised blocks with open sides: the snowy edge along the top of each side.
      server.runCommand("fill 2 -60 10 3 -60 10 minecraft:stone");
      server.runCommand("fill 5 -60 10 6 -60 10 minecraft:sand");
      server.runCommand("fill 8 -60 10 9 -60 10 minecraft:grass_block");
      server.runCommand("fill 11 -60 10 12 -60 10 minecraft:oak_planks");
      server.runCommand("fill 14 -60 10 15 -60 10 minecraft:cobblestone");
      // Plants painted whole (user, 2026-12-21): cactus, sugar cane, bamboo, sapling, mushroom,
      // berry bush and vines on a stone pillar.
      server.runCommand("setblock 2 -61 14 minecraft:sand");
      server.runCommand("fill 2 -60 14 2 -59 14 minecraft:cactus");
      server.runCommand("setblock 5 -61 14 minecraft:sand");
      server.runCommand("setblock 6 -61 14 minecraft:water");
      server.runCommand("fill 5 -60 14 5 -59 14 minecraft:sugar_cane");
      // On the leaves strip: bamboo and saplings need soil, or they drop as items.
      server.runCommand("fill 8 -61 14 10 -61 14 minecraft:grass_block");
      server.runCommand("fill 8 -60 14 8 -58 14 minecraft:bamboo");
      server.runCommand("setblock 10 -60 14 minecraft:oak_sapling");
      server.runCommand("setblock 11 -61 14 minecraft:podzol");
      server.runCommand("setblock 11 -60 14 minecraft:red_mushroom");
      server.runCommand("setblock 12 -60 14 minecraft:sweet_berry_bush[age=3]");
      server.runCommand("fill 14 -60 14 14 -58 14 minecraft:stone");
      server.runCommand("fill 14 -60 13 14 -58 13 minecraft:vine[south=true]");
      // Blocks lying down turn their side textures: the snowy edge must still land on top.
      server.runCommand("setblock 1 -60 20 minecraft:hay_block");
      server.runCommand("setblock 3 -60 20 minecraft:hay_block[axis=x]");
      server.runCommand("setblock 5 -60 20 minecraft:hay_block[axis=z]");
      server.runCommand("setblock 7 -60 20 minecraft:oak_log[axis=x]");
      server.runCommand("setblock 9 -60 20 minecraft:oak_log[axis=z]");
      server.runCommand("setblock 11 -60 20 minecraft:quartz_pillar[axis=x]");
      server.runCommand("setblock 13 -60 20 minecraft:barrel[facing=north]");
      // A pond (its bed stays bare), rails and redstone (bare), stairs, slab and fence on the
      // ground (snow like the ground), glass and a carved pumpkin (snow on top).
      server.runCommand("fill 0 -61 24 3 -61 27 minecraft:water");
      server.runCommand("setblock 5 -60 25 minecraft:rail");
      server.runCommand("setblock 6 -60 25 minecraft:redstone_wire");
      server.runCommand("setblock 7 -60 25 minecraft:repeater");
      server.runCommand("setblock 9 -60 25 minecraft:oak_stairs");
      server.runCommand("setblock 10 -60 25 minecraft:stone_slab");
      server.runCommand("setblock 11 -60 25 minecraft:oak_fence");
      server.runCommand("setblock 13 -60 25 minecraft:glass");
      server.runCommand("setblock 14 -60 25 minecraft:carved_pumpkin");
      // Blocks whose light or state shows on top stay bare; carpets and beds do not.
      server.runCommand("fill 0 -61 29 15 -61 40 minecraft:grass_block");
      server.runCommand("fill 0 -60 29 15 -60 40 minecraft:air");
      // Farmland first, away from x 8, where the player lands for the rims shot and tramples it.
      String[] bare = {
        "farmland[moisture=7]",
        "redstone_lamp",
        "redstone_lamp[lit=true]",
        "copper_bulb[lit=true]",
        "respawn_anchor[charges=2]",
        "sculk_sensor",
        "glowstone",
        "sea_lantern",
        "ochre_froglight",
        "shroomlight",
        "magma_block"
      };
      for (int index = 0; index < bare.length; index++) {
        server.runCommand("setblock " + (2 + index) + " -60 32 minecraft:" + bare[index]);
      }
      // Snow on the rims of open containers, never on their inner floor or contents.
      String[] rims = {
        "hopper", "composter", "composter[level=4]", "cauldron", "water_cauldron[level=3]"
      };
      for (int index = 0; index < rims.length; index++) {
        server.runCommand("setblock " + (3 + 2 * index) + " -60 36 minecraft:" + rims[index]);
      }
      server.runCommand("setblock 13 -60 36 minecraft:red_carpet");
      // Plants right under glass follow the ground: both get snow; under stone neither does.
      server.runCommand("fill 2 -61 40 13 -61 44 minecraft:grass_block");
      server.runCommand("fill 2 -60 41 13 -60 43 minecraft:short_grass");
      server.runCommand("fill 2 -59 41 7 -59 43 minecraft:glass");
      server.runCommand("fill 9 -59 41 13 -59 43 minecraft:stone");
      // A gate between fences (snow on all three), blocks that stay bare (lectern, shrieker, sticky
      // piston, suspicious sand), a red shrub, and leaves with and without glass right on top.
      server.runCommand("setblock 1 -60 50 minecraft:oak_fence[east=true]");
      server.runCommand("setblock 2 -60 50 minecraft:oak_fence_gate[facing=south]");
      server.runCommand("setblock 3 -60 50 minecraft:oak_fence[west=true]");
      server.runCommand("setblock 5 -60 50 minecraft:lectern");
      server.runCommand("setblock 6 -60 50 minecraft:sculk_shrieker");
      server.runCommand("setblock 7 -60 50 minecraft:sticky_piston[facing=up]");
      server.runCommand("setblock 8 -60 50 minecraft:suspicious_sand");
      server.runCommand("setblock 10 -60 50 minecraft:red_shrub");
      server.runCommand("setblock 12 -60 50 minecraft:oak_leaves[persistent=true]");
      server.runCommand("setblock 12 -59 50 minecraft:glass");
      server.runCommand("setblock 14 -60 50 minecraft:oak_leaves[persistent=true]");
      server.runCommand("time set 6000");
      server.runCommand("gamerule advance_time false");
      // Without random ticks the farmland does not dry out into snowy dirt.
      server.runCommand("gamerule random_tick_speed 0");
      context.runOnClient(minecraft -> minecraft.gui.hud.toggle());
      for (MonthDay day : new MonthDay[] {GROWING_DAY, FULL_COVER_DAY}) {
        context.runOnClient(
            minecraft -> {
              FestiveSeasonsState.setTestDay(day);
            });
        context.waitTicks(RELOAD_TICKS);
        String name = "ramp_dec" + day.getDayOfMonth();
        shot(context, server, "tp @p 8 -58 0 0 35", name + "_close");
        shot(context, server, "tp @p 8 -59.5 0 0 4", name + "_far");
        shot(context, server, "tp @p 8.5 -59 6 0 15", name + "_sides");
        shot(context, server, "tp @p 8 -58.5 8 0 12", name + "_plants");
        shot(context, server, "tp @p 7 -59 15.5 0 15", name + "_lying");
        shot(context, server, "tp @p 7 -57.5 20 0 30", name + "_mixed");
        shot(context, server, "tp @p 7.5 -56.5 27.5 0 45", name + "_bare");
        shot(context, server, "tp @p 8.5 -56.5 32.5 0 55", name + "_rims");
        shot(context, server, "tp @p 7.5 -60 37 0 0", name + "_roofed");
      }
      context.runOnClient(
          minecraft ->
              ShowcaseClientGameTest.showEveryFeature(
                  HolidayChoice.CHRISTMAS, true, SnowStyle.SNOWY_LEAVES));
      shot(context, server, "tp @p 7.5 -58 44.5 0 15", "ramp_details");
      // With no wait a high glass roof stops the snow, though it changes no light and sits in
      // another
      // chunk section than the ground; taking it away brings the snow back.
      shot(context, server, "tp @p 7 -58 57 0 10", "ramp_dome_none");
      server.runCommand("fill 3 -45 62 11 -45 70 minecraft:glass");
      context.waitTicks(SETTLE_TICKS);
      context.takeScreenshot("ramp_dome_placed");
      server.runCommand("fill 3 -45 62 11 -45 70 minecraft:air");
      context.waitTicks(SETTLE_TICKS);
      context.takeScreenshot("ramp_dome_removed");
      freshBlocksWaitForSnow(context, server);
      glassTowersKeepTheSnow(context, server);
      // The End has sky light too, but never snow (it filled with snow until 2026-12-22).
      // Away from the exit portal at 0, 0, which hid the glass.
      server.runCommand("execute in minecraft:the_end run forceload add 40 40 40 40");
      server.runCommand(
          "execute in minecraft:the_end run fill 36 90 36 44 90 48 minecraft:end_stone");
      server.runCommand("execute in minecraft:the_end run fill 39 91 43 41 92 43 minecraft:glass");
      server.runCommand("execute in minecraft:the_end run tp @p 40.5 91 38.5 0 15");
      context.waitTicks(END_TICKS);
      context.takeScreenshot("ramp_end");
      FestiveSeasonsState.setTestDay(null);
    }
    holidaysFollowTheDate(context);
    // Without copies the models must see no snow at all, or a Christmas that starts while the game
    // runs shows only the snow layers.
    context.runOnClient(
        minecraft -> {
          ShowcaseClientGameTest.showEveryFeature(HolidayChoice.HALLOWEEN, true, SnowStyle.CAP);
          minecraft.reloadResourcePacks();
        });
    context.waitTicks(RELOAD_TICKS);
    context.runOnClient(minecraft -> expectCopies(false));
  }

  /** Blocks just placed or dug out stay bare; a while later they are white like the rest. */
  private static void freshBlocksWaitForSnow(
      ClientGameTestContext context, TestServerContext server) {
    context.runOnClient(minecraft -> SnowSettling.setWaitForTests(FRESH_TICKS));
    server.runCommand("fill 3 -60 63 4 -60 63 minecraft:stone");
    server.runCommand("setblock 6 -60 63 minecraft:oak_stairs[facing=south]");
    server.runCommand("setblock 7 -60 63 minecraft:oak_fence");
    server.runCommand("setblock 8 -60 63 minecraft:short_grass");
    server.runCommand("setblock 9 -60 63 minecraft:oak_leaves[persistent=true]");
    server.runCommand("setblock 11 -61 61 minecraft:air");
    context.waitTicks(SETTLE_TICKS);
    context.takeScreenshot("ramp_fresh_bare");
    context.waitTicks(FRESH_TICKS);
    context.takeScreenshot("ramp_fresh_settled");
    // A roof does not melt the snow below it at once either.
    server.runCommand("fill 2 -55 62 10 -55 64 minecraft:glass");
    context.waitTicks(SETTLE_TICKS);
    context.takeScreenshot("ramp_covered_still_snowy");
    context.waitTicks(FRESH_TICKS);
    context.takeScreenshot("ramp_covered_bare");
    context.runOnClient(minecraft -> SnowSettling.setWaitForTests(0));
  }

  /**
   * Glass towers on ground at the top of its chunk section: Sodium's mesh view ends two blocks
   * above the section, and the third glass looked like a roof (user report, 2026-12-23).
   */
  private static void glassTowersKeepTheSnow(
      ClientGameTestContext context, TestServerContext server) {
    server.runCommand("fill 0 -49 65 14 -49 80 minecraft:grass_block");
    for (int height = 1; height <= 5; height++) {
      int x = 1 + 3 * (height - 1);
      server.runCommand(
          "fill " + x + " -48 74 " + x + " " + (-49 + height) + " 74 minecraft:glass");
    }
    shot(context, server, "tp @p 7.5 -48 67.5 0 12", "ramp_glass_towers");
  }

  /** With "By date" the look must change with the day alone: Halloween, vanilla, Christmas. */
  private static void holidaysFollowTheDate(ClientGameTestContext context) {
    context.runOnClient(
        minecraft -> {
          ShowcaseClientGameTest.showEveryFeature(HolidayChoice.AUTOMATIC, true, SnowStyle.CAP);
          expectLook(MonthDay.of(Month.OCTOBER, 31), true, false);
          expectLook(MonthDay.of(Month.NOVEMBER, 20), false, false);
          expectLook(MonthDay.of(Month.DECEMBER, 24), false, true);
          expectLook(MonthDay.of(Month.JANUARY, 7), false, false);
          FestiveSeasonsState.setTestDay(null);
        });
    context.waitTicks(RELOAD_TICKS);
  }

  private static void expectLook(MonthDay day, boolean halloween, boolean christmas) {
    FestiveSeasonsState.setTestDay(day);
    FestiveLook look = FestiveSeasonsState.look();
    if (look.halloween().pumpkinFaces() != halloween || look.snowyRoofs() != christmas) {
      throw new AssertionError("wrong holiday on " + day + ": " + look);
    }
  }

  private static void expectCopies(boolean built) {
    if (SnowySpriteSource.copiesBuilt() != built) {
      throw new AssertionError("snowy copies built: " + !built + ", expected " + built);
    }
    if ((SnowySpriteSource.coverage() > 0.0F) != built) {
      throw new AssertionError(
          "snow cover " + SnowySpriteSource.coverage() + " with copies built: " + built);
    }
  }

  private static void shot(
      ClientGameTestContext context, TestServerContext server, String tp, String name) {
    server.runCommand(tp);
    context.waitTicks(SETTLE_TICKS);
    context.takeScreenshot(name);
  }
}
