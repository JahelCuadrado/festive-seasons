package com.einsteinmods.festiveseasons.gametest;

import com.einsteinmods.festiveseasons.client.FestiveSeasonsState;
import com.einsteinmods.festiveseasons.client.model.SnowSettling;
import com.einsteinmods.festiveseasons.client.night.HalloweenNight;
import com.einsteinmods.festiveseasons.config.FestiveSeasonsSettings;
import com.einsteinmods.festiveseasons.core.BloodMoonNights;
import com.einsteinmods.festiveseasons.core.HolidayChoice;
import com.einsteinmods.festiveseasons.core.SantaFlight;
import com.einsteinmods.festiveseasons.core.SnowStyle;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Month;
import java.time.MonthDay;
import java.util.Locale;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BuiltinStructures;
import org.jspecify.annotations.Nullable;

/**
 * Dev only, never in the jar nor in {@code build}: records the mod page's animations in a village
 * of a normally generated world, with the default settings and only the date changed: {@code
 * ./gradlew --no-daemon recordDemoGifs} ({@code -PdemoOnly=snow-falls} records one clip). One
 * screenshot per frame goes to {@code build/demo-frames/<clip>}; {@code
 * src/gametest/encode-demo-gifs.sh} turns each folder into an animated WebP.
 */
public final class DemoGifsClientGameTest implements FabricClientGameTest {
  private static final String FRAMES_PROPERTY = "festiveseasons.demoFramesDir";
  private static final String ONLY = System.getProperty("festiveseasons.demoOnly", "");
  private static final String SEED = "2026";
  private static final int WIDTH = 960;
  private static final int HEIGHT = 540;
  private static final int VILLAGE_SEARCH_CHUNKS = 100;
  private static final int LOAD_TICKS = 300;
  private static final int RELOAD_TICKS = 200;
  private static final int SETTLE_TICKS = 60;

  /** The encoder plays a frame every 100 ms: two ticks, so everything moves at its real speed. */
  private static final int TICKS_PER_FRAME = 2;

  private static final double EYE_HEIGHT = 1.62;
  private static final int NOON = 6_000;
  private static final int DUSK = 11_500;
  private static final int NIGHTFALL = 13_400;

  /** Dark enough for bats, light enough to see them against the sky. */
  private static final int LATE_DUSK = 12_900;

  private static final int MIDNIGHT = 18_000;

  /** The moon is small in the sky: the flights across it are filmed zoomed in. */
  private static final int MOON_FOV = 35;

  private static final int TREES_FOV = 60;

  /** Left out at the start of a flight, while it is still far from the moon. */
  private static final int MOON_LEAD_TICKS = 40;

  /** Until the flight has left the moon behind. */
  private static final int MOON_FRAMES = 48;

  private static final int LID_EVENT = 1;
  private static final int MAX_PLANTINGS = 60;
  private static final int BUSHY_LEAVES = 65;
  private static final MonthDay SNOWED_IN = MonthDay.of(Month.DECEMBER, 20);
  private static final MonthDay HALLOWEEN = MonthDay.of(Month.OCTOBER, 31);
  private static final String PET = ",Owner:[I;1,2,3,4],PersistenceRequired:1b";

  private @Nullable TestServerContext server;
  private @Nullable Path clipDir;
  private int frame;

  /** Whether this run records the demo clips (the other client GameTests then skip). */
  static boolean recording() {
    return System.getProperty(FRAMES_PROPERTY) != null;
  }

  @Override
  public void runTest(ClientGameTestContext context) {
    if (!recording()) {
      return;
    }
    context.getInput().resizeWindow(WIDTH, HEIGHT);
    context.runOnClient(
        minecraft -> {
          SnowSettling.setWaitForTests(0);
          FestiveSeasonsState.update(FestiveSeasonsSettings.DEFAULTS);
          FestiveSeasonsState.setTestDay(SNOWED_IN);
        });
    context.waitTicks(RELOAD_TICKS);
    try (TestSingleplayerContext world =
        context
            .worldBuilder()
            .setUseConsistentSettings(false)
            .adjustSettings(settings -> settings.setSeed(SEED))
            .create()) {
      TestServerContext current = world.getServer();
      server = current;
      command("gamemode spectator @p");
      command("gamerule advance_time false");
      command("gamerule advance_weather false");
      command("gamerule spawn_mobs false");
      command("weather clear");
      command("time set " + NOON);
      BlockPos village =
          current.computeOnServer(
              minecraftServer -> {
                ServerLevel level = minecraftServer.overworld();
                // A plains village: open, level ground, so the camera has room.
                var found =
                    level
                        .getChunkSource()
                        .getGenerator()
                        .findNearestMapStructure(
                            level,
                            HolderSet.direct(
                                level
                                    .registryAccess()
                                    .lookupOrThrow(Registries.STRUCTURE)
                                    .getOrThrow(BuiltinStructures.VILLAGE_PLAINS)),
                            BlockPos.ZERO,
                            VILLAGE_SEARCH_CHUNKS,
                            false);
                if (found == null) {
                  throw new AssertionError("no plains village near the start of seed " + SEED);
                }
                return found.getFirst();
              });
      command(String.format(Locale.ROOT, "tp @p %d 140 %d", village.getX(), village.getZ()));
      context.waitTicks(LOAD_TICKS);
      world.getConnection().waitForChunksRender();
      BlockPos middle = ground(village.getX(), village.getZ());
      BlockPos stage =
          current.computeOnServer(
              minecraftServer -> flattestSpot(minecraftServer.overworld(), middle));
      System.out.println("Demo village at " + middle + ", stage at " + stage);
      context.runOnClient(minecraft -> minecraft.gui.hud.toggle());

      command(
          String.format(
              "fill %d %d %d %d %d %d air replace #minecraft:replaceable",
              stage.getX() - 8,
              stage.getY(),
              stage.getZ() - 8,
              stage.getX() + 8,
              stage.getY() + 1,
              stage.getZ() + 4));
      context.runOnClient(minecraft -> FestiveSeasonsState.setTestDay(HALLOWEEN));
      context.waitTicks(RELOAD_TICKS);
      halloweenCostumes(context, stage);
      petsAndCoffins(context, stage);
      halloweenNight(context, middle, stage);
      context.runOnClient(minecraft -> FestiveSeasonsState.setTestDay(SNOWED_IN));
      context.waitTicks(RELOAD_TICKS);
      snowFalls(context, middle);
      santaInTheSky(context, middle);
      northernLights(context, middle);
      beforeAndAfter(context, middle, stage);
      christmasLights(context, stage);
      clipDir = null;
      context.runOnClient(
          minecraft -> {
            minecraft.gui.hud.toggle();
            FestiveSeasonsState.setTestDay(null);
          });
    }
  }

  /** The same view of the village from the first snow to the last, a few days at a time. */
  private void snowFalls(ClientGameTestContext context, BlockPos middle) {
    if (skips("snow-falls")) {
      return;
    }
    command("time set " + NOON);
    orbitView(middle, 30, 16, 2, 215);
    startClip("snow-falls");
    for (int day = 1; day <= 15; day += 2) {
      MonthDay date = MonthDay.of(Month.DECEMBER, day);
      context.runOnClient(minecraft -> FestiveSeasonsState.setTestDay(date));
      context.waitTicks(RELOAD_TICKS);
      frames(context, day == 1 || day == 15 ? 16 : 6);
    }
    clipDir = null;
    context.runOnClient(minecraft -> FestiveSeasonsState.setTestDay(SNOWED_IN));
    context.waitTicks(RELOAD_TICKS);
  }

  /**
   * Round three spruces planted next to the houses, at dusk. Every tree is dressed here (a setting
   * of the mod), as one in five would leave it to chance.
   */
  private void christmasLights(ClientGameTestContext context, BlockPos stage) {
    if (skips("christmas-lights")) {
      return;
    }
    int[][] trees = {{0, 0}, {-4, 3}, {4, 2}};
    for (int[] tree : trees) {
      plantFullSpruce(stage.offset(tree[0], 0, tree[1]));
    }
    context.runOnClient(
        minecraft ->
            ShowcaseClientGameTest.showEveryFeature(
                HolidayChoice.CHRISTMAS, true, SnowStyle.SNOWY_LEAVES));
    command("time set " + NIGHTFALL);
    int fov = context.computeOnClient(minecraft -> minecraft.options.fov().get());
    context.runOnClient(minecraft -> minecraft.options.fov().set(TREES_FOV));
    orbitView(stage, 11, 5, 4, 240);
    context.waitTicks(RELOAD_TICKS);
    startClip("christmas-lights");
    orbit(context, stage, 11, 5, 4, 240, 30, 60);
    clipDir = null;
    context.runOnClient(minecraft -> minecraft.options.fov().set(fov));
  }

  /** Santa's sleigh in front of the moon, on a night with northern lights. */
  private void santaInTheSky(ClientGameTestContext context, BlockPos middle) {
    if (skips("santa-in-the-sky")) {
      return;
    }
    flightAcrossTheMoon(context, middle, "santa-in-the-sky", false);
  }

  /** A single frame: a still picture on the page. */
  private void northernLights(ClientGameTestContext context, BlockPos middle) {
    if (skips("northern-lights")) {
      return;
    }
    command("time set " + MIDNIGHT);
    place(middle.getX() + 0.5, middle.getY() + 14, middle.getZ() + 30, 180, -12);
    context.waitTicks(SETTLE_TICKS * 3);
    startClip("northern-lights");
    frames(context, 1);
    clipDir = null;
  }

  private void halloweenCostumes(ClientGameTestContext context, BlockPos stage) {
    if (skips("halloween-costumes")) {
      return;
    }
    command("time set " + DUSK);
    String[] trades = {"librarian", "cleric", "fisherman", "armorer", "nitwit", "farmer"};
    for (int index = 0; index < trades.length; index++) {
      summon(
          stage,
          "villager",
          -5.0 + 2.0 * index,
          0,
          ShowcaseClientGameTest.villager(trades[index], "plains"));
    }
    slide(context, "halloween-costumes", stage, 5.0, 70);
    clearStage(stage);
  }

  /** Two coffins that open and close, a dog in its skeleton suit, a cat with wings, the Reaper. */
  private void petsAndCoffins(ClientGameTestContext context, BlockPos stage) {
    if (skips("pets-and-coffins")) {
      return;
    }
    command("time set " + DUSK);
    int x = stage.getX();
    int y = stage.getY();
    int z = stage.getZ();
    command(String.format("setblock %d %d %d chest[facing=north]", x, y, z));
    command(String.format("setblock %d %d %d chest[facing=north]", x + 2, y, z));
    summon(stage, "wolf", -1.6, -0.4, PET);
    summon(stage, "cat", 4.0, -0.6, PET);
    summon(stage, "wandering_trader", -3.6, 0.4, "");
    summon(stage, "trader_llama", -5.6, 0.8, "");
    place(x + 0.5, y + 0.4, z - 4.5, 0, 14);
    context.waitTicks(SETTLE_TICKS);
    startClip("pets-and-coffins");
    frames(context, 8);
    lids(x, y, z, true);
    frames(context, 14);
    lids(x, y, z, false);
    frames(context, 6);
    for (int step = 1; step <= 40; step++) {
      double t = ease(step / 40.0);
      place(x + 0.5 - 4.0 * t, y + 0.4, z - 4.5, 0, 14);
      frames(context, 1);
    }
    frames(context, 8);
    clipDir = null;
    clearStage(stage);
  }

  /** The witch across the moon, then a flock and a spirit over the village ground. */
  private void halloweenNight(ClientGameTestContext context, BlockPos middle, BlockPos stage) {
    if (!skips("witch-in-the-sky")) {
      flightAcrossTheMoon(context, middle, "witch-in-the-sky", true);
    }
    if (skips("halloween-night")) {
      return;
    }
    command("time set " + LATE_DUSK);
    int x = stage.getX();
    int y = stage.getY();
    int z = stage.getZ();
    place(x + 0.5, y + 1, z - 8, 0, -8);
    context.waitTicks(SETTLE_TICKS);
    context.runOnClient(
        minecraft ->
            HalloweenNight.sendFlock(minecraft, minecraft.level, x, y + 4.0, z + 4.0, 1.0));
    context.waitTicks(20);
    context.runOnClient(
        minecraft -> HalloweenNight.sendSpiritAt(minecraft, minecraft.level, x + 2.5, z - 1.0));
    context.waitTicks(40);
    startClip("halloween-night");
    frames(context, 55);
    clipDir = null;
  }

  /** Whatever flies past the moon tonight, from entering its disc to leaving it. */
  private void flightAcrossTheMoon(
      ClientGameTestContext context, BlockPos middle, String name, boolean red) {
    long day = 8;
    while (!SantaFlight.isSantaNight(day)
        || BloodMoonNights.isRed(day * SantaFlight.TICKS_PER_DAY + SantaFlight.START_TICK) != red) {
      day += 8;
    }
    long start = day * SantaFlight.TICKS_PER_DAY + SantaFlight.START_TICK;
    command("time set " + start);
    place(middle.getX() + 0.5, middle.getY() + 14, middle.getZ() + 0.5, -90, -60);
    int fov = context.computeOnClient(minecraft -> minecraft.options.fov().get());
    context.runOnClient(minecraft -> minecraft.options.fov().set(MOON_FOV));
    context.waitTicks(SETTLE_TICKS * 2);
    command("gamerule advance_time true");
    command("time set " + start);
    context.waitTicks(MOON_LEAD_TICKS);
    startClip(name);
    frames(context, MOON_FRAMES);
    clipDir = null;
    context.runOnClient(minecraft -> minecraft.options.fov().set(fov));
    command("gamerule advance_time false");
  }

  /**
   * Stills for the page, each view twice from the same spot: {@code before-*} as vanilla, {@code
   * after-*} at Christmas. {@code src/gametest/join-before-after.py} puts each pair side by side.
   */
  private void beforeAndAfter(ClientGameTestContext context, BlockPos middle, BlockPos stage) {
    if (skips("before-after")) {
      return;
    }
    BlockPos door =
        server()
            .computeOnServer(
                minecraftServer -> nearestDoor(minecraftServer.overworld(), middle, stage));
    Direction out =
        server()
            .computeOnServer(
                minecraftServer -> {
                  ServerLevel level = minecraftServer.overworld();
                  Direction facing = level.getBlockState(door).getValue(DoorBlock.FACING);
                  return level.canSeeSky(door.relative(facing, 2)) ? facing : facing.getOpposite();
                });
    Direction side = out.getClockWise();
    for (int step = 2; step <= 3; step++) {
      // The house stands one step above the ground.
      BlockPos chest = door.below().relative(out).relative(side, step);
      String half = step == 2 ? "left" : "right";
      command(
          String.format(
              "setblock %d %d %d chest[facing=%s,type=%s]",
              chest.getX(), chest.getY(), chest.getZ(), out.getSerializedName(), half));
    }
    summon(stage, "wandering_trader", 0, 0, "");
    summon(stage, "trader_llama", -2.0, 0.6, "");
    summon(stage, "snow_golem", 2.0, 0, "");
    summon(stage, "villager", 3.8, 0, ShowcaseClientGameTest.villager("librarian", "plains"));
    summon(stage, "wolf", -3.8, -0.4, PET + ",Sitting:1b");
    startClip("before-after");
    for (boolean after : new boolean[] {false, true}) {
      String prefix = after ? "after-" : "before-";
      context.runOnClient(
          minecraft -> {
            if (after) {
              FestiveSeasonsState.update(FestiveSeasonsSettings.DEFAULTS);
            } else {
              ShowcaseClientGameTest.showEveryFeature(
                  HolidayChoice.NONE, false, SnowStyle.SNOWY_LEAVES);
            }
          });
      context.waitTicks(RELOAD_TICKS);
      command("time set " + NOON);
      orbitView(middle, 30, 16, 2, 215);
      still(context, prefix + "village");
      BlockPos eye = door.relative(out, 6).relative(side, 1);
      place(eye.getX() + 0.5, eye.getY() + 0.6, eye.getZ() + 0.5, out.getOpposite().toYRot(), 2);
      still(context, prefix + "home");
      place(stage.getX() + 0.5, stage.getY() + 0.2, stage.getZ() - 4.5, 0, 6);
      still(context, prefix + "neighbours");
      command("time set " + NIGHTFALL);
      orbitView(middle, 30, 12, 2, 215);
      still(context, prefix + "night");
    }
    clipDir = null;
    clearStage(stage);
  }

  private void still(ClientGameTestContext context, String name) {
    Path dir = clipDir;
    if (dir == null) {
      throw new AssertionError("no clip started");
    }
    context.waitTicks(SETTLE_TICKS * 2);
    context.takeScreenshot(
        TestScreenshotOptions.of(name).disableCounterPrefix().withDestinationDir(dir));
  }

  /** The lower half of the door closest to the stage, at most 40 blocks round the village. */
  private static BlockPos nearestDoor(ServerLevel level, BlockPos middle, BlockPos stage) {
    BlockPos best = null;
    for (BlockPos pos :
        BlockPos.betweenClosed(middle.offset(-40, -8, -40), middle.offset(40, 14, 40))) {
      BlockState state = level.getBlockState(pos);
      if (state.getBlock() instanceof DoorBlock
          && state.getValue(DoorBlock.HALF) == DoubleBlockHalf.LOWER
          && (best == null || pos.distSqr(stage) < best.distSqr(stage))) {
        best = pos.immutable();
      }
    }
    if (best == null) {
      throw new AssertionError("no door in the village at " + middle);
    }
    return best;
  }

  // Scene ----------------------------------------------------------------------------------------

  /** The centre of the most level 15x9 patch of dry, open ground near {@code middle}. */
  private static BlockPos flattestSpot(ServerLevel level, BlockPos middle) {
    BlockPos best = middle;
    int bestRange = Integer.MAX_VALUE;
    for (int dx = -40; dx <= 40; dx += 2) {
      for (int dz = -40; dz <= 40; dz += 2) {
        int low = Integer.MAX_VALUE;
        int high = Integer.MIN_VALUE;
        boolean dry = true;
        for (int x = -7; x <= 7 && dry; x++) {
          for (int z = -6; z <= 2 && dry; z++) {
            int blockX = middle.getX() + dx + x;
            int blockZ = middle.getZ() + dz + z;
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, blockX, blockZ);
            low = Math.min(low, y);
            high = Math.max(high, y);
            dry = level.getFluidState(new BlockPos(blockX, y - 1, blockZ)).isEmpty();
          }
        }
        if (dry && high - low < bestRange) {
          bestRange = high - low;
          best = new BlockPos(middle.getX() + dx, low, middle.getZ() + dz);
        }
      }
    }
    return best;
  }

  private BlockPos ground(int x, int z) {
    return server()
        .computeOnServer(
            minecraftServer ->
                minecraftServer
                    .overworld()
                    .getHeightmapPos(
                        Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, new BlockPos(x, 0, z)));
  }

  /** Vanilla's spruces come out anywhere from bare to bushy: plants again until one is bushy. */
  private void plantFullSpruce(BlockPos foot) {
    BlockPos low = foot.offset(-3, 0, -3);
    BlockPos high = foot.offset(3, 14, 3);
    for (int tries = 0; tries < MAX_PLANTINGS; tries++) {
      command(
          String.format(
              "place feature minecraft:spruce %d %d %d", foot.getX(), foot.getY(), foot.getZ()));
      int leaves =
          server()
              .computeOnServer(
                  minecraftServer -> {
                    int count = 0;
                    for (BlockPos pos : BlockPos.betweenClosed(low, high)) {
                      if (minecraftServer.overworld().getBlockState(pos).is(Blocks.SPRUCE_LEAVES)) {
                        count++;
                      }
                    }
                    return count;
                  });
      if (leaves >= BUSHY_LEAVES) {
        return;
      }
      for (String block : new String[] {"spruce_leaves", "spruce_log"}) {
        command(
            String.format(
                "fill %d %d %d %d %d %d air replace %s",
                low.getX(), low.getY(), low.getZ(), high.getX(), high.getY(), high.getZ(), block));
      }
    }
    throw new AssertionError("no bushy spruce at " + foot);
  }

  /** A still mob on the stage, facing the camera in the north. */
  private void summon(BlockPos stage, String type, double dx, double dz, String extraNbt) {
    command(
        String.format(
            Locale.ROOT,
            "summon minecraft:%s %.2f %d %.2f {NoAI:1b,Tags:[\"demo\"],Rotation:[180f,0f]%s}",
            type,
            stage.getX() + 0.5 + dx,
            stage.getY(),
            stage.getZ() + 0.5 + dz,
            extraNbt));
  }

  private void clearStage(BlockPos stage) {
    command("tp @e[tag=demo] ~ -200 ~");
    command("kill @e[tag=demo]");
    command(
        String.format(
            "fill %d %d %d %d %d %d air replace chest",
            stage.getX() - 7,
            stage.getY(),
            stage.getZ() - 2,
            stage.getX() + 7,
            stage.getY(),
            stage.getZ() + 2));
  }

  private void lids(int x, int y, int z, boolean open) {
    server()
        .runOnServer(
            minecraftServer -> {
              for (int offset : new int[] {0, 2}) {
                minecraftServer
                    .overworld()
                    .blockEvent(
                        new BlockPos(x + offset, y, z), Blocks.CHEST, LID_EVENT, open ? 1 : 0);
              }
            });
  }

  // Camera ---------------------------------------------------------------------------------------

  /** Along the row on the stage, {@code distance} blocks in front of it. */
  private void slide(
      ClientGameTestContext context, String name, BlockPos stage, double distance, int steps) {
    double y = stage.getY() + 0.2;
    double z = stage.getZ() + 0.5 - distance;
    place(stage.getX() + 4.5, y, z, 0, 8);
    context.waitTicks(SETTLE_TICKS);
    startClip(name);
    frames(context, 6);
    for (int step = 1; step <= steps; step++) {
      place(stage.getX() + 4.5 - 8.0 * ease(step / (double) steps), y, z, 0, 8);
      frames(context, 1);
    }
    frames(context, 8);
    clipDir = null;
  }

  private void orbit(
      ClientGameTestContext context,
      BlockPos middle,
      double radius,
      double height,
      double aimHeight,
      double startDegrees,
      double sweepDegrees,
      int steps) {
    for (int step = 0; step <= steps; step++) {
      orbitView(middle, radius, height, aimHeight, startDegrees + sweepDegrees * step / steps);
      frames(context, 1);
    }
  }

  private void orbitView(
      BlockPos middle, double radius, double height, double aimHeight, double degrees) {
    double angle = Math.toRadians(degrees);
    double dx = Math.cos(angle) * radius;
    double dz = Math.sin(angle) * radius;
    float yaw = (float) Math.toDegrees(Math.atan2(dx, -dz));
    float pitch = (float) Math.toDegrees(Math.atan2(height - aimHeight, radius));
    place(
        middle.getX() + 0.5 + dx,
        middle.getY() + height - EYE_HEIGHT,
        middle.getZ() + 0.5 + dz,
        yaw,
        pitch);
  }

  private void place(double x, double feetY, double z, float yaw, float pitch) {
    command(String.format(Locale.ROOT, "tp @p %.3f %.3f %.3f %.2f %.2f", x, feetY, z, yaw, pitch));
  }

  private static double ease(double t) {
    return t * t * (3.0 - 2.0 * t);
  }

  // Recording ------------------------------------------------------------------------------------

  private static boolean skips(String name) {
    return !ONLY.isEmpty() && !ONLY.contains(name);
  }

  private void startClip(String name) {
    Path dir = Path.of(System.getProperty(FRAMES_PROPERTY)).resolve(name);
    try {
      Files.createDirectories(dir);
      try (var old = Files.list(dir)) {
        for (Path file : old.toList()) {
          Files.delete(file);
        }
      }
    } catch (IOException failure) {
      throw new AssertionError("cannot prepare " + dir, failure);
    }
    clipDir = dir;
    frame = 0;
  }

  private void frames(ClientGameTestContext context, int count) {
    Path dir = clipDir;
    if (dir == null) {
      throw new AssertionError("no clip started");
    }
    for (int index = 0; index < count; index++) {
      context.waitTicks(TICKS_PER_FRAME);
      context.takeScreenshot(
          TestScreenshotOptions.of(String.format(Locale.ROOT, "%04d", frame++))
              .disableCounterPrefix()
              .withDestinationDir(dir));
    }
  }

  private void command(String command) {
    server().runCommand(command);
  }

  private TestServerContext server() {
    TestServerContext current = server;
    if (current == null) {
      throw new AssertionError("no world");
    }
    return current;
  }
}
