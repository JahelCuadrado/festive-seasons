package com.einsteinmods.festiveseasons.gametest;

import com.einsteinmods.festiveseasons.client.menu.HolidaySplashes;
import com.einsteinmods.festiveseasons.client.model.SnowSettling;
import com.einsteinmods.festiveseasons.client.night.HalloweenNight;
import com.einsteinmods.festiveseasons.client.sound.DistantSounds;
import com.einsteinmods.festiveseasons.core.BloodMoonNights;
import com.einsteinmods.festiveseasons.core.HolidayChoice;
import com.einsteinmods.festiveseasons.core.SnowStyle;
import java.util.List;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;

/**
 * Close shots of Halloween round the house: coffin chests, leaf wreaths, dressed pets, the black
 * cat costume and the blood moon.
 */
public final class HalloweenHomesClientGameTest implements FabricClientGameTest {
  private static final int LONG_SETTLE = 60;
  private static final int SETTLE = 12;
  private static final int VIEW_DISTANCE = 6;
  private static final int TICKS_PER_DAY = 24_000;

  /** Ticks a flock takes to the middle of its way ({@code FLOCK_REACH / FLOCK_SPEED}). */
  private static final int FLOCK_MIDDLE_TICKS = 148;

  /** The moon phase repeats every this many nights, starting full. */
  private static final int MOON_CYCLE = 8;

  /** Evening, the moon half way up in the east. */
  private static final int MOON_CLIMBING = 15_000;

  /** The chest block event that says how many players have it open. */
  private static final int LID_EVENT = 1;

  private static final AABB MOBS = new AABB(-20, -64, -10, 46, -50, 24);
  private static final String PET = ",Owner:[I;1,2,3,4],PersistenceRequired:1b";

  @Override
  public void runTest(ClientGameTestContext context) {
    if (DemoGifsClientGameTest.recording()) {
      return;
    }
    context.runOnClient(minecraft -> SnowSettling.setWaitForTests(0));
    context.getInput().resizeWindow(1280, 720);
    context.runOnClient(minecraft -> minecraft.options.renderDistance().set(VIEW_DISTANCE));
    context.runOnClient(
        minecraft ->
            ShowcaseClientGameTest.showEveryFeature(
                HolidayChoice.HALLOWEEN, true, SnowStyle.SNOWY_LEAVES));
    titleScreen(context);
    context.runOnClient(HalloweenHomesClientGameTest::checkSounds);
    try (TestSingleplayerContext world = context.worldBuilder().create()) {
      TestServerContext server = world.getServer();
      server.runCommand("gamerule advance_time false");
      server.runCommand("gamerule spawn_mobs false");
      server.runCommand("gamemode spectator @p");
      server.runCommand("time set 6000");
      context.runOnClient(minecraft -> minecraft.gui.hud.toggle());
      build(server);
      server.runCommand("tp @p 6 -58 0 0 10");
      context.waitTicks(LONG_SETTLE);
      context.runOnClient(minecraft -> ShowcaseClientGameTest.faceNorth(minecraft, MOBS));
      shoot(context, server, "tp @p 2 -57.8 2.6 0 35", "home_coffins");
      shoot(context, server, "tp @p 1.5 -56.6 4.6 0 65", "home_coffins_above");
      openCoffins(server, true);
      shoot(context, server, "tp @p 2 -57.8 2.6 0 35", "home_coffins_open");
      openCoffins(server, false);
      shoot(context, server, "tp @p 8.5 -59.2 2.6 0 0", "home_wreaths");
      shoot(context, server, "tp @p 19 -60.2 3.9 0 12", "home_wolves");
      shoot(context, server, "tp @p 20.8 -59.6 7.9 130 25", "home_wolves_back");
      shoot(context, server, "tp @p 16.2 -59.9 6 -90 20", "home_wolves_side");
      shoot(context, server, "tp @p 25 -60.0 3.2 0 14", "home_cats");
      shoot(context, server, "tp @p 27.2 -59.4 7.8 140 25", "home_cats_back");
      shoot(context, server, "tp @p 31.5 -59.7 3.2 0 0", "home_black_cat");
      shoot(context, server, "tp @p -6 -59.7 3.4 0 0", "home_skeleton");
      shoot(context, server, "tp @p -7.8 -59.5 7.2 -135 5", "home_skeleton_back");
      reaper(context, server);
      shoot(context, server, "tp @p 43.5 -59.8 2.0 0 -14", "home_eaves");
      eyes(context, server);
      bats(context, server);
      bloodMoon(context, server);
      context.runOnClient(minecraft -> minecraft.gui.hud.toggle());
    }
  }

  /** A new title screen, since the open one keeps the splash it picked before Halloween was set. */
  private static void titleScreen(ClientGameTestContext context) {
    context.runOnClient(
        minecraft -> {
          if (HolidaySplashes.pick() == null) {
            throw new AssertionError("no Halloween splash on the title screen");
          }
          minecraft.gui.setScreen(new TitleScreen());
        });
    context.waitTicks(LONG_SETTLE);
    context.takeScreenshot("home_title");
  }

  private static void build(TestServerContext server) {
    server.runCommand("setblock 0 -60 6 chest[facing=north]");
    server.runCommand("setblock 2 -60 6 chest[facing=north,type=left]");
    server.runCommand("setblock 3 -60 6 chest[facing=north,type=right]");
    server.runCommand("setblock 5 -60 6 trapped_chest[facing=north]");
    for (int x = 8; x <= 9; x++) {
      String wood = x == 8 ? "oak" : "spruce";
      server.runCommand("setblock " + x + " -60 6 " + wood + "_door[half=lower]");
      server.runCommand("setblock " + x + " -59 6 " + wood + "_door[half=upper]");
    }
    ShowcaseClientGameTest.summon(server, "wolf", 18.0, 6.0, PET);
    ShowcaseClientGameTest.summon(server, "wolf", 20.0, 6.0, PET + ",Sitting:1b");
    ShowcaseClientGameTest.summon(server, "cat", 24.0, 5.5, PET);
    ShowcaseClientGameTest.summon(server, "cat", 26.0, 5.5, PET + ",Sitting:1b");
    ShowcaseClientGameTest.summon(
        server, "villager", 31.5, 5.5, ShowcaseClientGameTest.villager("nitwit", "plains"));
    ShowcaseClientGameTest.summon(
        server, "villager", -6.0, 5.5, ShowcaseClientGameTest.villager("armorer", "plains"));
    ShowcaseClientGameTest.summon(server, "wandering_trader", 34.0, 6.0, "");
    ShowcaseClientGameTest.summon(server, "trader_llama", 36.5, 6.5, "");
    server.runCommand("fill 40 -57 6 47 -57 6 spruce_stairs[facing=south]");
    server.runCommand("fill 40 -60 7 47 -57 7 spruce_planks");
    server.runCommand("fill 50 -60 12 62 -56 12 oak_leaves[persistent=true]");
  }

  /** Lifts or shuts the lids as {@code ChestBlockEntity#triggerEvent} does for a player. */
  private static void openCoffins(TestServerContext server, boolean open) {
    server.runOnServer(
        minecraft -> {
          for (int x : new int[] {0, 2, 3}) {
            minecraft
                .overworld()
                .blockEvent(new BlockPos(x, -60, 6), Blocks.CHEST, LID_EVENT, open ? 1 : 0);
          }
        });
  }

  /** The wandering trader and one of his llamas, front and back. */
  private static void reaper(ClientGameTestContext context, TestServerContext server) {
    shoot(context, server, "tp @p 34.8 -59.8 3.6 0 10", "home_reaper");
    shoot(context, server, "tp @p 37.6 -59.0 9.4 140 18", "home_reaper_back");
  }

  /** Eyes opening on a dark hedge, sent at once instead of waiting for them. */
  private static void eyes(ClientGameTestContext context, TestServerContext server) {
    server.runCommand("time set 18000");
    server.runCommand("tp @p 56 -59.5 0 0 -4");
    context.waitTicks(LONG_SETTLE);
    context.runOnClient(
        minecraft -> {
          for (int pair = 0; pair < 6; pair++) {
            HalloweenNight.sendEyes(minecraft, minecraft.level, minecraft.player);
          }
        });
    context.waitTicks(SETTLE);
    context.takeScreenshot("home_eyes");
    server.runCommand("time set 6000");
  }

  /** Every sound of the mod is known, and every file it names exists. */
  private static void checkSounds(Minecraft minecraft) {
    for (Identifier id :
        List.of(DistantSounds.WOLF_HOWL, DistantSounds.CROW_CAW, DistantSounds.SLEIGH_BELLS)) {
      WeighedSoundEvents event = minecraft.getSoundManager().getSoundEvent(id);
      if (event == null) {
        throw new AssertionError("unknown sound " + id);
      }
      RandomSource random = RandomSource.create(1L);
      for (int i = 0; i < 20; i++) {
        Identifier file = event.getSound(random).getPath();
        if (minecraft.getResourceManager().getResource(file).isEmpty()) {
          throw new AssertionError(id + " has no file " + file);
        }
      }
    }
  }

  /** A flock crossing ahead as vanilla's bat model, then as the drawn sprites. */
  private static void bats(ClientGameTestContext context, TestServerContext server) {
    server.runCommand("time set 18000");
    server.runCommand("tp @p 0 -58 -30 180 -20");
    context.waitTicks(LONG_SETTLE);
    context.runOnClient(
        minecraft -> HalloweenNight.sendFlock(minecraft, minecraft.level, 0, -58, -40, 1.0));
    context.waitTicks(FLOCK_MIDDLE_TICKS - 8);
    for (int shot = 1; shot <= 3; shot++) {
      context.waitTicks(4);
      context.takeScreenshot("home_bats_" + shot);
    }
    context.waitTicks(FLOCK_MIDDLE_TICKS + 40);
    server.runCommand("time set 6000");
  }

  /** The first full moon that is red and the first that is not, from the same spot. */
  private static void bloodMoon(ClientGameTestContext context, TestServerContext server) {
    for (boolean red : new boolean[] {true, false}) {
      long time = MOON_CLIMBING;
      while (BloodMoonNights.isRed(time) != red) {
        time += (long) MOON_CYCLE * TICKS_PER_DAY;
      }
      server.runCommand("time set " + time);
      shoot(context, server, "tp @p 0 -50 0 -90 -40", red ? "home_moon_red" : "home_moon_white");
    }
  }

  private static void shoot(
      ClientGameTestContext context, TestServerContext server, String view, String name) {
    ShowcaseClientGameTest.shot(context, server, view, name, SETTLE);
  }
}
